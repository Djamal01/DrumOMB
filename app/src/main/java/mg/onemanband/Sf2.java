package mg.onemanband;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Lecteur SF2 limité à un preset de batterie : zones, accordage, atténuation. Sans modulateurs ni effets. */
public final class Sf2 {
    private static final class Chunk { int start, len; }

    private static int u16(byte[] d, int p) { return Wav.le(d, p, 2); }

    private static void scan(byte[] d, int from, int to, Map<String, Chunk> found) throws IOException {
        for (int p = from; p + 8 <= to; ) {
            String id = new String(d, p, 4, "ISO-8859-1");
            int len = Wav.le(d, p + 4, 4);
            if (len < 0 || len > to - p - 8) throw new IOException("SF2 tronqué");
            if (id.equals("LIST") && len >= 4) scan(d, p + 12, p + 8 + len, found);
            else { Chunk c = new Chunk(); c.start = p + 8; c.len = len; found.put(id, c); }
            p += 8 + len + (len & 1);
        }
    }

    /** Charge le premier preset de la banque 128 (GM) ou 127 (XG), sinon le premier preset. */
    public static int load(byte[] d, SoundBank bank) throws IOException {
        try { return read(d, bank); }
        catch (RuntimeException e) { throw new IOException("SF2 corrompu"); }
    }

    private static int read(byte[] d, SoundBank bank) throws IOException {
        if (d.length < 12 || d[0] != 'R' || d[8] != 's' || d[9] != 'f') throw new IOException("Ce n'est pas un SF2");
        Map<String, Chunk> c = new HashMap<>();
        scan(d, 12, d.length, c);
        for (String id : new String[]{"smpl", "phdr", "pbag", "pgen", "inst", "ibag", "igen", "shdr"})
            if (!c.containsKey(id)) throw new IOException("SF2 incomplet : " + id);
        Chunk ph = c.get("phdr");
        int presets = ph.len / 38 - 1, chosen = -1;
        for (int i = 0; i < presets; i++) {
            int b = u16(d, ph.start + i * 38 + 22);
            if ((b == 128 || b == 127) && (chosen < 0 || u16(d, ph.start + i * 38 + 20) == 0)) chosen = i;
            if (chosen == i && u16(d, ph.start + i * 38 + 20) == 0) break;
        }
        if (chosen < 0) chosen = 0;
        if (presets < 1) throw new IOException("SF2 sans preset");
        int bag0 = u16(d, ph.start + chosen * 38 + 24), bag1 = u16(d, ph.start + (chosen + 1) * 38 + 24);
        Chunk pb = c.get("pbag"), pg = c.get("pgen"), in = c.get("inst"), ib = c.get("ibag"), ig = c.get("igen"), sh = c.get("shdr");
        int count = 0;
        for (int bag = bag0; bag < bag1; bag++) {
            int inst = -1;
            for (int g = u16(d, pb.start + bag * 4); g < u16(d, pb.start + (bag + 1) * 4); g++)
                if (u16(d, pg.start + g * 4) == 41) inst = u16(d, pg.start + g * 4 + 2);
            if (inst < 0) continue;
            int z0 = u16(d, in.start + inst * 22 + 20), z1 = u16(d, in.start + (inst + 1) * 22 + 20);
            Map<Integer, Integer> global = new HashMap<>();
            for (int z = z0; z < z1; z++) {
                Map<Integer, Integer> gen = new HashMap<>(global);
                for (int g = u16(d, ib.start + z * 4); g < u16(d, ib.start + (z + 1) * 4); g++)
                    gen.put(u16(d, ig.start + g * 4), u16(d, ig.start + g * 4 + 2));
                if (!gen.containsKey(53)) { if (z == z0) global = gen; continue; }
                int range = gen.getOrDefault(43, 127 << 8), lo = range & 255, hi = range >> 8;
                int vel = gen.getOrDefault(44, 127 << 8), velLo = vel & 255, velHi = vel >> 8;
                int s = sh.start + gen.get(53) * 46;
                int begin = Wav.le(d, s + 20, 4), end = Wav.le(d, s + 24, 4), rate = Wav.le(d, s + 36, 4);
                int root = gen.getOrDefault(58, d[s + 40] & 255);
                double cents = (short) (int) gen.getOrDefault(52, 0) + d[s + 41] + 100 * (short) (int) gen.getOrDefault(51, 0);
                float gain = (float) Math.pow(10, -Math.max(0, (short) (int) gen.getOrDefault(48, 0)) * 0.4 / 200);
                int frames = Math.min(end - begin, Math.min(rate * 6, c.get("smpl").len / 2 - begin));
                if (begin < 0 || frames <= 0 || rate < 4000) continue;
                float[] raw = new float[frames];
                for (int i = 0; i < frames; i++) raw[i] = (short) u16(d, c.get("smpl").start + (begin + i) * 2) / 32768f * gain;
                for (int key = lo; key <= Math.min(hi, 127); key++) {
                    double step = (double) rate / bank.rate * Math.pow(2, ((key - root) * (gen.getOrDefault(56, 100)) + cents) / 1200);
                    if (bank.put(key, velLo, velHi, Wav.resample(raw, step, bank.rate * 6))) count++;
                }
            }
        }
        if (count == 0) throw new IOException("Aucun son utilisable dans ce SF2");
        return count;
    }
}

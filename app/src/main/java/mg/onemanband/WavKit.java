package mg.onemanband;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Kit WAV rangé dans un seul fichier : suite de (note, contenu WAV). */
public final class WavKit {
    private static final int MAGIC = 0x574B4954;

    /** "36.wav", "36_kick.wav" ou un nom d'instrument. -1 si inconnu. */
    public static int noteFromName(String file) {
        String n = file.toLowerCase(Locale.ROOT);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,3})(\\D|$)").matcher(n);
        if (m.find()) { int v = Integer.parseInt(m.group(1)); if (v <= 127) return v; }
        String[] words = {"kick", "snare", "clap", "rim", "open", "hat", "floor", "tom", "crash", "ride", "cowbell", "tamb"};
        int[] notes = {36, 38, 39, 37, 46, 42, 43, 48, 49, 51, 56, 54};
        for (int i = 0; i < words.length; i++) if (n.contains(words[i])) return notes[i];
        return -1;
    }

    /** "38_v64.wav" : couche jouée jusqu'à la vélocité 64. Sans suffixe : 127. */
    public static int velocityFromName(String file) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("_v(\\d{1,3})\\.").matcher(file.toLowerCase(Locale.ROOT));
        int v = m.find() ? Integer.parseInt(m.group(1)) : 127;
        return v >= 1 && v <= 127 ? v : 127;
    }

    public static int key(String file) {
        int note = noteFromName(file);
        return note < 0 ? -1 : note + 128 * velocityFromName(file);
    }

    public static byte[] pack(Map<Integer, byte[]> sounds) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(b);
        out.writeInt(MAGIC);
        for (Map.Entry<Integer, byte[]> e : sounds.entrySet()) {
            out.writeShort(e.getKey()); out.writeInt(e.getValue().length); out.write(e.getValue());
        }
        return b.toByteArray();
    }

    public static boolean isPack(byte[] d) { return d.length >= 4 && d[0] == 'W' && d[1] == 'K' && d[2] == 'I' && d[3] == 'T'; }

    public static SoundBank load(byte[] data, int rate) throws IOException {
        SoundBank bank = new SoundBank(rate);
        if (!isPack(data)) { Sf2.load(data, bank); return bank; }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        in.readInt();
        java.util.TreeMap<Integer, float[]> layers = new java.util.TreeMap<>();
        while (in.available() > 0) {
            int key = in.readUnsignedShort(), len = in.readInt();
            if (len < 0 || len > in.available()) throw new IOException("Kit corrompu");
            byte[] wav = new byte[len];
            in.readFully(wav);
            try { layers.put((key & 127) * 128 + (key >> 7 & 127), Wav.decode(wav, rate)); } catch (IOException e) { /* ce son reste sur le repli */ }
        }
        int note = -1, lo = 0;
        for (Map.Entry<Integer, float[]> e : layers.entrySet()) {
            if (e.getKey() / 128 != note) { note = e.getKey() / 128; lo = 0; }
            int hi = e.getKey() % 128;
            bank.put(note, lo, hi, e.getValue());
            lo = hi + 1;
        }
        if (bank.loaded() == 0) throw new IOException("Aucun son lisible dans ce kit");
        return bank;
    }

    public static Map<Integer, byte[]> empty() { return new LinkedHashMap<>(); }
}

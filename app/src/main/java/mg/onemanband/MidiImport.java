package mg.onemanband;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lit un .sty ou .mid : garde seulement les canaux MIDI 9 et 10. Le bloc CASM n'est pas lu. */
public final class MidiImport {
    public static final int MAX_BYTES = 2_000_000, MAX_NOTES = 100_000;

    private static final class Reader {
        final byte[] d; int p, end;
        Reader(byte[] d) { this.d = d; end = d.length; }
        int u8() throws IOException { if (p >= end) throw new IOException("Fichier tronqué"); return d[p++] & 255; }
        int num(int n) throws IOException { int v = 0; while (n-- > 0) v = v << 8 | u8(); return v; }
        int var() throws IOException {
            int v = 0;
            for (int i = 0; i < 4; i++) { int b = u8(); v = v << 7 | b & 127; if (b < 128) return v; }
            throw new IOException("Valeur MIDI invalide");
        }
        void skip(int n) throws IOException { if (n < 0 || n > end - p) throw new IOException("Fichier tronqué"); p += n; }
    }

    public static Style parse(byte[] data) throws IOException {
        if (data == null || data.length < 14) throw new IOException("Fichier vide ou trop court");
        if (data.length > MAX_BYTES) throw new IOException("Fichier trop gros (max 2 Mo)");
        Reader r = new Reader(data);
        if (r.num(4) != 0x4D546864) throw new IOException("Ce n'est pas un fichier MIDI ou .sty");
        int headerLen = r.num(4);
        r.num(2);
        int tracks = r.num(2), division = r.num(2);
        if (division <= 0 || (division & 0x8000) != 0) throw new IOException("Format de temps non pris en charge");
        r.skip(headerLen - 6);

        List<long[]> notes = new ArrayList<>();
        List<Object[]> markers = new ArrayList<>();
        Style out = new Style();
        int num = 4, den = 4;
        boolean tempoSet = false;
        long last = 0;
        for (int tr = 0; tr < tracks && data.length - r.p >= 8; tr++) {
            r.end = data.length;
            int id = r.num(4), len = r.num(4);
            if (id != 0x4D54726B) break;
            if (len < 0 || len > data.length - r.p) throw new IOException("Piste tronquée");
            r.end = r.p + len;
            long tick = 0; int status = 0;
            while (r.p < r.end) {
                tick += r.var();
                int b = r.u8();
                if (b == 0xFF) {
                    int type = r.u8(), n = r.var(), start = r.p;
                    r.skip(n);
                    if (type == 6) markers.add(new Object[]{tick, new String(data, start, n, "ISO-8859-1").trim()});
                    if (type == 0x51 && n == 3) {
                        int us = (data[start] & 255) << 16 | (data[start + 1] & 255) << 8 | data[start + 2] & 255;
                        if (us > 0 && !tempoSet && (tempoSet = true)) out.bpm = Math.max(30, Math.min(300, Math.round(60_000_000f / us)));
                    }
                    if (type == 0x58 && n >= 2) {
                        int a = data[start] & 255, e = data[start + 1] & 255;
                        if (a >= 1 && a <= 16 && e <= 4) { num = a; den = 1 << e; }
                    }
                    status = 0;
                } else if (b == 0xF0 || b == 0xF7) {
                    r.skip(r.var());
                    status = 0;
                } else {
                    int first;
                    if (b >= 128) { if (b >= 0xF0) throw new IOException("Événement non pris en charge"); status = b; first = r.u8(); }
                    else { if (status == 0) throw new IOException("Données MIDI corrompues"); first = b; }
                    int kind = status & 0xF0, second = kind == 0xC0 || kind == 0xD0 ? 0 : r.u8();
                    int ch = status & 15;
                    if (kind == 0x90 && second > 0) {
                        if (notes.size() >= MAX_NOTES) throw new IOException("Trop de notes");
                        notes.add(new long[]{tick, first, second, ch});
                    }
                }
                last = Math.max(last, tick);
            }
            r.p = r.end;
        }
        // .sty (CASM ou marqueurs de section) : canaux 9 et 10. MIDI ordinaire : canal 10 seul.
        boolean style = false;
        for (Object[] m : markers) style |= sectionFor((String) m[1]) >= 0;
        boolean[] drum = drumChannels(data, style);
        notes.removeIf(n -> !drum[(int) n[3]]);
        if (notes.isEmpty()) throw new IOException("Aucune batterie trouvée (canaux 9 et 10)");

        int barTicks = Pattern.PPQ * 4 * num / den;
        double scale = (double) Pattern.PPQ / division;
        int found = 0;
        for (int i = 0; i < markers.size(); i++) {
            int section = sectionFor((String) markers.get(i)[1]);
            if (section < 0 || out.sections[section] != null) continue;
            long from = (Long) markers.get(i)[0], to = last;
            for (Object[] m : markers) if ((Long) m[0] > from) to = Math.min(to, (Long) m[0]);
            Pattern p = build(notes, from, to, scale, barTicks);
            if (!p.isEmpty()) { out.sections[section] = p; found++; }
        }
        if (found == 0) {
            out.sections[Style.MAIN] = build(notes, 0, last + 1, scale, barTicks);
            out.warning = "Aucune section reconnue : tout est dans Var A. ";
        }
        if (out.sections[Style.MAIN] == null) {
            for (Pattern p : out.sections) if (p != null) { out.sections[Style.MAIN] = p; break; }
        }
        return out;
    }

    /** Le CASM indique la destination de chaque canal source : seul ce qui va en batterie est gardé. */
    public static boolean[] drumChannels(byte[] d, boolean style) {
        boolean[] toDrum = new boolean[16], toOther = new boolean[16];
        for (int i = 0; i + 18 <= d.length; i++) {
            boolean ctab = d[i] == 'C' && d[i + 1] == 't' && (d[i + 2] == 'a' && d[i + 3] == 'b' || d[i + 2] == 'b' && d[i + 3] == '2');
            if (!ctab) continue;
            int source = d[i + 8] & 255, destination = d[i + 17] & 255;
            if (source > 15 || destination > 15) continue;
            style = true;
            if (destination == 8 || destination == 9) toDrum[source] = true; else toOther[source] = true;
        }
        boolean[] drum = new boolean[16];
        for (int c = 0; c < 16; c++) drum[c] = toDrum[c] || !toOther[c] && (c == 9 || c == 8 && style);
        return drum;
    }

    private static Pattern build(List<long[]> notes, long from, long to, double scale, int barTicks) {
        long span = Math.max(1, Math.round((to - from) * scale));
        Pattern p = new Pattern(barTicks, (int) Math.min(Pattern.MAX_BARS, (span + barTicks - 1) / barTicks));
        for (long[] n : notes) {
            if (n[0] < from || n[0] >= to) continue;
            long t = Math.round((n[0] - from) * scale);
            if (t < p.length) p.add((int) t, Kit.channelFor((int) n[1]), (int) n[2], (int) n[1]);
        }
        return p;
    }

    static int sectionFor(String marker) {
        String m = marker.toLowerCase(Locale.ROOT);
        if (m.startsWith("intro")) return Style.INTRO;
        if (m.startsWith("ending")) return Style.ENDING;
        for (int i = 0; i < 4; i++) {
            char c = (char) ('a' + i);
            if (m.equals("main " + c)) return Style.MAIN + i;
            if (m.equals("fill in " + c + c)) return Style.FILL + i;
        }
        return -1;
    }
}

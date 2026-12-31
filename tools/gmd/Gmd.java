import mg.onemanband.*;
import javax.sound.midi.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Convertit le Groove MIDI Dataset (Google Magenta, CC BY 4.0) en rythmes RAONA.
 * Usage : java Gmd <dossier contenant info.csv> <sortie.zip>
 */
public class Gmd {
    static final class Hit { final long tick; final int note, vel; Hit(long t, int n, int v) { tick = t; note = n; vel = v; } }
    static final class Take {
        String drummer, style, type, sig; int bpm, barTicks; List<Hit> hits = new ArrayList<>(); int bars;
        String genre() { return style.split("/")[0]; }
    }
    static final int BLOCK = 32, MIN_BARS = 8;

    /** Pads Roland TD-11 -> General MIDI, pour que les kits SF2 ordinaires répondent. */
    static int gm(int n) {
        switch (n) {
            case 22: return 42;
            case 26: return 46;
            case 40: return 38;
            case 58: return 43;
            default: return n;
        }
    }

    static Take load(Path root, Map<String, String> row) throws Exception {
        Take t = new Take();
        t.drummer = row.get("drummer"); t.style = row.get("style"); t.type = row.get("beat_type");
        t.sig = row.get("time_signature").replace('-', '/');
        t.bpm = Math.max(30, Math.min(300, Integer.parseInt(row.get("bpm"))));
        String[] s = t.sig.split("/");
        t.barTicks = Pattern.PPQ * 4 * Integer.parseInt(s[0]) / Integer.parseInt(s[1]);
        Sequence seq = MidiSystem.getSequence(root.resolve(row.get("midi_filename")).toFile());
        double scale = (double) Pattern.PPQ / seq.getResolution();
        for (Track tr : seq.getTracks())
            for (int i = 0; i < tr.size(); i++) {
                MidiMessage m = tr.get(i).getMessage();
                if (m instanceof ShortMessage) {
                    ShortMessage x = (ShortMessage) m;
                    if (x.getCommand() == ShortMessage.NOTE_ON && x.getData2() > 0)
                        t.hits.add(new Hit(Math.round(tr.get(i).getTick() * scale), gm(x.getData1()), x.getData2()));
                }
            }
        t.hits.sort(Comparator.comparingLong(h -> h.tick));
        // La dernière mesure n'est comptée que si elle est presque entière.
        if (!t.hits.isEmpty()) t.bars = (int) ((t.hits.get(t.hits.size() - 1).tick + t.barTicks / 4) / t.barTicks);
        return t;
    }

    /** Extrait des mesures ; une frappe jouée un peu en avance reste sur le premier temps. */
    static Pattern cut(Take t, int bar, int bars) {
        long from = (long) bar * t.barTicks, to = from + (long) bars * t.barTicks, early = 8;
        Pattern p = new Pattern(t.barTicks, bars);
        for (Hit h : t.hits)
            if (h.tick >= from - early && h.tick < to - early && Kit.channelFor(h.note) >= 0)
                p.add((int) Math.max(0, h.tick - from), Kit.channelFor(h.note), h.vel, h.note);
        return p;
    }

    static int count(Take t, int bar, int bars) {
        long from = (long) bar * t.barTicks - 8, to = from + (long) bars * t.barTicks;
        int n = 0;
        for (Hit h : t.hits) if (h.tick >= from && h.tick < to) n++;
        return n;
    }

    /** Empreinte à la double croche : deux extraits qui sonnent pareil sont écartés. */
    static String print(Take t, int bar) {
        long from = (long) bar * t.barTicks, to = from + 2L * t.barTicks;
        TreeSet<String> set = new TreeSet<>();
        for (Hit h : t.hits)
            if (h.tick >= from - 8 && h.tick < to - 8 && h.vel > 30)
                set.add(Math.round((h.tick - from) / (Pattern.PPQ / 4.0)) + ":" + h.note);
        return set.toString();
    }

    /** Quatre passages différents d'un bloc, du plus simple au plus chargé. */
    static List<Integer> windows(Take t, int start, int end, Set<String> seen) {
        List<Integer> all = new ArrayList<>(), sizes = new ArrayList<>();
        for (int b = start; b + 2 <= end; b += 2) { all.add(b); sizes.add(count(t, b, 2)); }
        List<Integer> out = new ArrayList<>();
        if (all.size() < 4) return out;
        Collections.sort(sizes);
        int least = Math.max(8, sizes.get(sizes.size() / 2) * 6 / 10);
        List<Integer> good = new ArrayList<>();
        Set<String> local = new HashSet<>();
        for (int b : all) {
            String f = print(t, b);
            if (count(t, b, 2) >= least && !seen.contains(f) && local.add(f)) good.add(b);
        }
        if (good.size() < 4) return out;
        for (int i = 0; i < 4; i++) out.add(good.get(i * (good.size() - 1) / 3));
        for (int b : out) seen.add(print(t, b));
        out.sort(Comparator.comparingInt(b -> count(t, b, 2)));
        return out;
    }

    static Style style(Take t, List<Integer> w, int start, List<Take> fills) {
        Style st = new Style();
        st.bpm = t.bpm;
        for (int v = 0; v < 4; v++) st.sections[Style.MAIN + v] = cut(t, w.get(v), 2);
        // Fills du même batteur et du même style ; à défaut, la mesure la plus chargée du passage.
        int busiest = w.get(0);
        for (int b : w) for (int k = 0; k < 2; k++) if (count(t, b + k, 1) > count(t, busiest, 1)) busiest = b + k;
        for (int v = 0; v < 4; v++) {
            Pattern p = null;
            if (!fills.isEmpty()) { Take f = fills.get(v % fills.size()); p = cut(f, Math.max(0, f.bars - 1), 1); }
            if (p == null || p.isEmpty()) p = cut(t, busiest, 1);
            st.sections[Style.FILL + v] = p;
        }
        st.sections[Style.INTRO] = cut(t, start, 2);
        if (st.sections[Style.INTRO].isEmpty()) st.sections[Style.INTRO] = cut(t, w.get(0), 2);
        Pattern end = new Pattern(t.barTicks, 1);
        for (Hit h : t.hits) {
            long at = h.tick - (long) w.get(0) * t.barTicks;
            if (at >= -8 && at < t.barTicks / 2 && Kit.channelFor(h.note) >= 0) end.add((int) Math.max(0, at), Kit.channelFor(h.note), h.vel, h.note);
        }
        end.add(t.barTicks / 2, Kit.channelFor(36), 120, 36);
        end.add(t.barTicks / 2, Kit.channelFor(49), 115, 49);
        st.sections[Style.ENDING] = end;
        return st;
    }

    static List<Map<String, String>> csv(Path f) throws IOException {
        List<String> lines = Files.readAllLines(f);
        String[] head = lines.get(0).split(",", -1);
        List<Map<String, String>> out = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] c = line.split(",", -1);
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < head.length && i < c.length; i++) row.put(head[i].trim(), c[i].trim());
            out.add(row);
        }
        return out;
    }

    static String title(String s) {
        s = s.replace('/', ' ').replace('-', ' ').replace('_', ' ').replaceAll("groove\\d+", "").trim();
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        List<Take> beats = new ArrayList<>();
        Map<String, List<Take>> fills = new HashMap<>();
        for (Map<String, String> row : csv(root.resolve("info.csv"))) {
            Take t = load(root, row);
            if (t.type.equals("fill")) {
                if (!t.hits.isEmpty()) fills.computeIfAbsent(t.drummer + "|" + t.genre() + "|" + t.sig, k -> new ArrayList<>()).add(t);
            } else if (t.bars >= MIN_BARS) beats.add(t);
        }
        beats.sort(Comparator.comparing((Take t) -> t.style).thenComparingInt(t -> t.bpm).thenComparing(t -> t.drummer));
        Library lib = new Library(Files.createTempDirectory("pack").toFile());
        Set<String> seen = new HashSet<>();
        Map<String, Integer> numbers = new TreeMap<>(), genres = new TreeMap<>();
        Random rnd = new Random(1);
        int total = 0;
        for (Take t : beats) {
            List<Take> f = new ArrayList<>(fills.getOrDefault(t.drummer + "|" + t.genre() + "|" + t.sig, Collections.emptyList()));
            Collections.shuffle(f, rnd);
            for (int start = 0; start + MIN_BARS <= t.bars; start += BLOCK) {
                List<Integer> w = windows(t, start, Math.min(t.bars, start + BLOCK), seen);
                if (w.isEmpty()) continue;
                Style st = style(t, w, start, f);
                String name = title(t.style);
                int n = numbers.merge(name, 1, Integer::sum);
                String genre = "Live " + title(t.genre());
                genres.merge(genre, 1, Integer::sum);
                String id = "gmd-" + (++total);
                lib.write(lib.data(Library.STYLES, id), st.toBytes());
                Properties p = new Properties();
                p.setProperty("name", name + String.format(" %02d", n));
                p.setProperty("bpm", "" + st.bpm); p.setProperty("sig", t.sig);
                p.setProperty("genre", genre);
                lib.saveMeta(Library.STYLES, id, p);
                if (total >= 1900) break;
            }
            if (total >= 1900) break;
        }
        File zip = new File(args[1]);
        try (OutputStream o = new FileOutputStream(zip)) { lib.exportZip(o); }

        // Contrôle : réimport comme dans l'application, puis chaque rythme est lu et joué.
        Library check = new Library(Files.createTempDirectory("check").toFile());
        try (InputStream in = new FileInputStream(zip)) { if (check.importZip(in, false) != total) throw new AssertionError("import"); }
        for (Library.Item it : check.list(Library.STYLES, "")) {
            Style st = Style.fromBytes(check.read(Library.STYLES, it.id));
            Engine e = new Engine(8000);
            e.setStyle(st); e.countInBars = 0;
            if (!e.start(true)) throw new AssertionError("lecture " + it.name);
            e.render(new short[32000]);
        }
        System.out.println(total + " rythmes, " + zip.length() / 1024 + " Ko");
        System.out.println(genres);
    }
}

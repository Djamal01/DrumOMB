package mg.onemanband;

/** Table "note source = note cible". Les lignes invalides sont ignorées, jamais bloquantes. */
public final class DrumMap {
    public final int[] to = new int[128];
    public int entries, badLines;

    public DrumMap() { for (int i = 0; i < 128; i++) to[i] = -1; }

    public static DrumMap parse(String text) {
        DrumMap m = new DrumMap();
        if (text == null) return m;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] kv = t.split("[=,;:]");
            try {
                int from = Integer.parseInt(kv[0].trim()), dest = Integer.parseInt(kv[1].trim());
                if (from < 0 || from > 127 || dest < 0 || dest > 127) { m.badLines++; continue; }
                m.to[from] = dest;
                m.entries++;
            } catch (RuntimeException e) { m.badLines++; }
        }
        return m;
    }
}

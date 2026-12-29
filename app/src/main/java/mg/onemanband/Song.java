package mg.onemanband;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class Song {
    public String name = "Chanson", style = "", kit = "", map = "", key = "", notes = "";
    public int bpm = 100;
    public boolean lockTempo;
    /** {section, mesures} */
    public final List<int[]> steps = new ArrayList<>();

    public Properties save() {
        Properties p = new Properties();
        p.setProperty("name", name); p.setProperty("style", style); p.setProperty("kit", kit);
        p.setProperty("map", map); p.setProperty("key", key); p.setProperty("notes", notes);
        p.setProperty("bpm", "" + bpm); p.setProperty("lock", "" + lockTempo); p.setProperty("steps", stepsText());
        return p;
    }

    public static Song load(Properties p) {
        Song s = new Song();
        s.name = p.getProperty("name", "Chanson"); s.style = p.getProperty("style", ""); s.kit = p.getProperty("kit", "");
        s.map = p.getProperty("map", ""); s.key = p.getProperty("key", ""); s.notes = p.getProperty("notes", "");
        try { s.bpm = Math.max(30, Math.min(300, Integer.parseInt(p.getProperty("bpm", "100")))); } catch (NumberFormatException e) { s.bpm = 100; }
        s.lockTempo = Boolean.parseBoolean(p.getProperty("lock"));
        s.setSteps(p.getProperty("steps", ""));
        return s;
    }

    public String stepsText() {
        StringBuilder b = new StringBuilder();
        for (int[] s : steps) b.append(Style.NAMES[s[0]]).append(' ').append(s[1]).append('\n');
        return b.toString();
    }

    /** Une étape par ligne, ex. "Var A 16". Renvoie le nombre de lignes refusées. */
    public int setSteps(String text) {
        steps.clear();
        int bad = 0;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            int cut = t.lastIndexOf(' '), section = -1, bars = 0;
            if (cut > 0) {
                for (int i = 0; i < Style.COUNT; i++) if (Style.NAMES[i].equalsIgnoreCase(t.substring(0, cut).trim())) section = i;
                try { bars = Integer.parseInt(t.substring(cut + 1)); } catch (NumberFormatException e) { bars = 0; }
            }
            if (section < 0 || bars < 1 || bars > 999 || steps.size() >= 200) bad++;
            else steps.add(new int[]{section, bars});
        }
        return bad;
    }
}

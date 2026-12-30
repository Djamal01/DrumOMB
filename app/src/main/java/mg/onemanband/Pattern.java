package mg.onemanband;

import java.util.ArrayList;
import java.util.List;

/** Un motif : des frappes placées en ticks (96 par noire). */
public final class Pattern {
    public static final int PPQ = 96, STEP = PPQ / 4, MAX_BARS = 64, MAX_HITS_PER_TICK = 128;
    public final int barTicks;
    public final int length;
    private final List<List<int[]>> hits;
    public int rejected;

    public Pattern(int barTicks, int bars) {
        this.barTicks = Math.max(STEP, Math.min(barTicks, PPQ * 16));
        this.length = this.barTicks * Math.max(1, Math.min(bars, MAX_BARS));
        hits = new ArrayList<>(length);
        for (int i = 0; i < length; i++) hits.add(null);
    }

    public void add(int tick, int channel, int velocity) { add(tick, channel, velocity, Kit.noteFor(channel)); }

    public void add(int tick, int channel, int velocity, int note) {
        if (tick < 0 || tick >= length || channel < 0 || channel >= Kit.CHANNELS || velocity <= 0) { rejected++; return; }
        List<int[]> list = hits.get(tick);
        if (list == null) { list = new ArrayList<>(2); hits.set(tick, list); }
        for (int[] h : list) if (h[0] == channel && h[2] == note) { h[1] = Math.max(h[1], Math.min(velocity, 127)); return; }
        if (list.size() >= MAX_HITS_PER_TICK) { rejected++; return; }
        list.add(new int[]{channel, Math.min(velocity, 127), note < 0 || note > 127 ? Kit.noteFor(channel) : note});
    }

    public List<int[]> at(int tick) { return tick >= 0 && tick < length ? hits.get(tick) : null; }

    public boolean has(int tick, int channel) {
        List<int[]> list = at(tick);
        if (list != null) for (int[] h : list) if (h[0] == channel) return true;
        return false;
    }

    public void toggle(int tick, int channel) {
        if (has(tick, channel)) hits.get(tick).removeIf(h -> h[0] == channel);
        else add(tick, channel, 100);
    }

    /** Plus forte vélocité de cette note entre from (inclus) et to (exclu), 0 si aucune frappe. */
    public int velocity(int from, int to, int note) {
        int v = 0;
        for (int t = from; t < to; t++) if (at(t) != null) for (int[] h : at(t)) if (h[2] == note) v = Math.max(v, h[1]);
        return v;
    }

    public void setVelocity(int from, int to, int note, int velocity) {
        for (int t = from; t < to; t++) if (at(t) != null) for (int[] h : at(t)) if (h[2] == note) h[1] = Math.max(1, Math.min(127, velocity));
    }

    public void clear(int from, int to, int note) {
        for (int t = from; t < to; t++) if (at(t) != null) hits.get(t).removeIf(h -> h[2] == note);
    }

    /** Copie sur un autre nombre de mesures : répète le motif s'il faut l'allonger. */
    public Pattern resized(int bars) {
        Pattern p = new Pattern(barTicks, bars);
        for (int t = 0; t < p.length; t++) if (at(t % length) != null) for (int[] h : at(t % length)) p.add(t, h[0], h[1], h[2]);
        return p;
    }

    /** Recale chaque frappe sur la grille (en ticks). */
    public Pattern quantized(int grid) {
        Pattern p = new Pattern(barTicks, length / barTicks);
        int step = Math.max(1, grid);
        for (int t = 0; t < length; t++) if (at(t) != null) {
            int q = Math.round((float) t / step) * step % length;
            for (int[] h : at(t)) p.add(q, h[0], h[1], h[2]);
        }
        return p;
    }

    /** Toutes les notes utilisées dans le motif, triées. */
    public java.util.TreeSet<Integer> notes() {
        java.util.TreeSet<Integer> set = new java.util.TreeSet<>();
        for (List<int[]> l : hits) if (l != null) for (int[] h : l) set.add(h[2]);
        return set;
    }

    public boolean isEmpty() {
        for (List<int[]> l : hits) if (l != null && !l.isEmpty()) return false;
        return true;
    }
}

package mg.onemanband;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Sons en mémoire, un par note MIDI, avec repli : table, note brute, famille, kit intégré. */
public final class SoundBank {
    public static final int MAX_SAMPLES = 24_000_000;
    public final int rate;
    private static final class Layer {
        final int lo, hi; final float[] data;
        Layer(int lo, int hi, float[] data) { this.lo = lo; this.hi = hi; this.data = data; }
    }
    private final List<List<Layer>> notes = new ArrayList<>();
    private final float[][] builtin = new float[Kit.CHANNELS][];
    private final float[][] percussion = new float[128][];
    public final float[] clickSound;
    private DrumMap map;
    private int total;
    public int fallbacks;

    public SoundBank(int rate) {
        this.rate = rate;
        for (int i = 0; i < 128; i++) notes.add(new ArrayList<>(1));
        Random rnd = new Random(1);
        float[] dur = {.35f, .22f, .12f, .05f, .35f, .35f, .28f, 1.2f, .6f, .14f, .25f, .22f, .2f, .06f, .2f, .05f};
        float[] freq = {55, 190, 800, 0, 0, 100, 160, 0, 540, 0, 560, 280, 420, 1800, 330, 900};
        float[] noise = {0, .7f, .5f, 1, 1, .1f, .1f, 1, .5f, 1, .05f, .08f, .15f, .05f, .3f, .5f};
        for (int c = 0; c < Kit.CHANNELS; c++) builtin[c] = synth(dur[c], freq[c], noise[c], c == 0, rnd);
        clickSound = synth(.03f, 1500, 0, false, rnd);
        // note, fréquence (Hz), durée (ms), part de bruit (%)
        int[][] table = {{41,80,350,10},{43,95,340,10},{45,115,320,10},{47,135,300,10},{48,165,280,10},{50,200,260,10},
            {54,0,180,100},{69,0,90,100},{70,0,50,100},{82,0,110,100},{56,560,250,5},{67,900,200,3},{68,670,220,3},
            {80,4200,80,3},{81,4200,900,3},{60,520,120,8},{61,390,140,8},{62,330,60,10},{63,310,220,8},{64,220,260,8},
            {65,470,200,15},{66,330,230,15},{73,0,70,100},{74,0,250,100},{75,2400,60,3},{76,1200,70,5},{77,800,80,5}};
        for (int[] p : table) percussion[p[0]] = synth(p[2] / 1000f, p[1], p[3] / 100f, false, rnd);
    }

    private float[] synth(float seconds, float freq, float noise, boolean sweep, Random rnd) {
        float[] s = new float[(int) (seconds * rate)];
        double phase = 0; float prev = 0;
        for (int i = 0; i < s.length; i++) {
            float t = (float) i / s.length;
            double f = sweep ? freq * (1 + 2 * Math.exp(-t * 18)) : freq;
            phase += 2 * Math.PI * f / rate;
            float white = rnd.nextFloat() * 2 - 1, high = (white - prev) * .5f;
            prev = white;
            float tone = freq > 0 ? (float) Math.sin(phase) : 0;
            s[i] = (tone * (1 - noise) + high * noise) * (float) Math.exp(-5 * t) * Math.min(1, (s.length - i) / 64f);
        }
        return s;
    }

    public boolean put(int note, float[] sample) { return put(note, 0, 127, sample); }

    /** Une couche par plage de vélocité ; le premier son d'une plage gagne. Faux si refusé. */
    public boolean put(int note, int lo, int hi, float[] sample) {
        if (note < 0 || note > 127 || lo > hi || sample == null || sample.length == 0 || total + sample.length > MAX_SAMPLES) return false;
        for (Layer l : notes.get(note)) if (l.lo == lo && l.hi == hi) return false;
        notes.get(note).add(new Layer(lo, hi, sample));
        total += sample.length;
        return true;
    }

    /** Échantillons en mémoire. */
    public int size() { return total; }

    public int loaded() {
        int n = 0;
        for (List<Layer> l : notes) if (!l.isEmpty()) n++;
        return n;
    }

    /** La couche qui contient la vélocité, sinon la plus proche. */
    private float[] layer(int note, int velocity) {
        Layer best = null;
        int distance = Integer.MAX_VALUE;
        for (Layer l : notes.get(note)) {
            int d = velocity < l.lo ? l.lo - velocity : velocity > l.hi ? velocity - l.hi : 0;
            if (d < distance) { best = l; distance = d; }
        }
        return best == null ? null : best.data;
    }

    public void setMap(DrumMap m) { map = m; fallbacks = 0; }

    public float[] sound(int channel, int note) { return sound(channel, note, 100); }

    public float[] sound(int channel, int note, int velocity) {
        if (note < 0 || note > 127) note = Kit.noteFor(channel);
        if (map != null && map.to[note] >= 0 && !notes.get(map.to[note]).isEmpty()) return layer(map.to[note], velocity);
        if (!notes.get(note).isEmpty()) return layer(note, velocity);
        if (loaded() > 0) fallbacks++;
        if (!notes.get(Kit.noteFor(channel)).isEmpty()) return layer(Kit.noteFor(channel), velocity);
        for (int n = 0; n < 128; n++) if (!notes.get(n).isEmpty() && Kit.channelFor(n) == channel) return layer(n, velocity);
        return percussion[note] != null ? percussion[note] : builtin[channel];
    }
}

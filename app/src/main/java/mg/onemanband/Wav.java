package mg.onemanband;

import java.io.IOException;

/** WAV PCM 8/16/24/32 bits ou flottant, converti en mono à la fréquence de sortie. */
public final class Wav {
    static int le(byte[] d, int p, int n) {
        int v = 0;
        for (int i = n - 1; i >= 0; i--) v = v << 8 | d[p + i] & 255;
        return v;
    }

    public static float[] decode(byte[] d, int outRate) throws IOException {
        if (d.length < 44 || d[0] != 'R' || d[1] != 'I' || d[8] != 'W') throw new IOException("WAV invalide");
        int format = 0, channels = 0, rate = 0, bits = 0, start = -1, size = 0;
        for (int p = 12; p + 8 <= d.length; ) {
            String id = new String(d, p, 4, "ISO-8859-1");
            int len = le(d, p + 4, 4);
            if (len < 0 || len > d.length - p - 8) len = d.length - p - 8;
            if (id.equals("fmt ") && len >= 16) {
                format = le(d, p + 8, 2); channels = le(d, p + 10, 2); rate = le(d, p + 12, 4); bits = le(d, p + 22, 2);
                if (format == 0xFFFE && len >= 26) format = le(d, p + 32, 2);
            }
            if (id.equals("data")) { start = p + 8; size = len; }
            p += 8 + len + (len & 1);
        }
        boolean pcm = format == 1 && (bits == 8 || bits == 16 || bits == 24 || bits == 32), real = format == 3 && bits == 32;
        if (start < 0 || channels < 1 || channels > 8 || rate < 4000 || rate > 192000 || !(pcm || real)) throw new IOException("WAV non pris en charge");
        int bytes = bits / 8, frames = size / (bytes * channels);
        if (frames == 0) throw new IOException("WAV vide");
        float[] mono = new float[Math.min(frames, rate * 6)];
        for (int i = 0; i < mono.length; i++) {
            float sum = 0;
            for (int c = 0; c < channels; c++) {
                int p = start + (i * channels + c) * bytes, v = le(d, p, bytes);
                if (real) sum += Float.intBitsToFloat(v);
                else if (bits == 8) sum += (v - 128) / 128f;
                else sum += (v << (32 - bits)) / 2147483648f;
            }
            float x = sum / channels;
            mono[i] = x >= -4 && x <= 4 ? x : 0;
        }
        return resample(mono, (double) rate / outRate, outRate * 6);
    }

    static float[] resample(float[] in, double step, int max) {
        int n = (int) Math.max(1, Math.min(max, in.length / step));
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double x = i * step;
            int k = (int) x;
            if (k >= in.length) break;
            float a = in[k], b = k + 1 < in.length ? in[k + 1] : 0;
            out[i] = a + (float) (x - k) * (b - a);
        }
        return out;
    }
}

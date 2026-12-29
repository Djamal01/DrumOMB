package mg.onemanband;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/** Thème clair bleu ciel et composants dessinés sur mesure. */
public final class Ui {
    public static final int INK = 0xFF0B2A45, SOFT = 0xFF5B7A95, SKY = 0xFF14A8FF, DEEP = 0xFF0A6FD1, WHITE = 0xFFFFFFFF,
        FLASH = 0xFFFFD02E, GREEN = 0xFF18C98B, RED = 0xFFFF4D5E, SCREEN = 0xFF06223B, CYAN = 0xFF7FE3FF, LINE = 0xFFB9D7EE;

    public static final int NONE = 0, PLAY = 1, STOP = 2, PREV = 3, NEXT = 4, MENU = 5, LOCK = 6, MORE = 7, STAR = 8, BOLT = 9, UNLOCK = 10, SEARCH = 11;

    static float dp(View v, float d) { return d * v.getResources().getDisplayMetrics().density; }

    static void text(Canvas c, Paint p, String s, float x, float y, float size, float maxWidth, int color, Paint.Align align) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextAlign(align);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        p.setTextSize(size);
        float w = p.measureText(s);
        if (maxWidth > 0 && w > maxWidth) p.setTextSize(size * maxWidth / w);
        c.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p);
    }

    static Path bolt(float cx, float cy, float h) {
        float[] pts = {.12f, -.5f, -.3f, .08f, -.04f, .08f, -.14f, .5f, .3f, -.1f, .03f, -.1f};
        Path path = new Path();
        path.moveTo(cx + pts[0] * h, cy + pts[1] * h);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(cx + pts[i] * h, cy + pts[i + 1] * h);
        path.close();
        return path;
    }

    static void icon(Canvas c, Paint p, int icon, float cx, float cy, float s, int color) {
        p.setShader(null);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        Path path = new Path();
        float h = s / 2;
        switch (icon) {
            case PLAY: path.moveTo(cx - h * .7f, cy - h); path.lineTo(cx + h, cy); path.lineTo(cx - h * .7f, cy + h); path.close(); c.drawPath(path, p); break;
            case STOP: c.drawRoundRect(new RectF(cx - h * .8f, cy - h * .8f, cx + h * .8f, cy + h * .8f), s * .1f, s * .1f, p); break;
            case PREV: case NEXT: {
                float d = icon == NEXT ? 1 : -1;
                path.moveTo(cx - d * h, cy - h * .8f); path.lineTo(cx + d * h * .35f, cy); path.lineTo(cx - d * h, cy + h * .8f); path.close();
                c.drawPath(path, p);
                c.drawRect(cx + d * h * .55f - s * .08f, cy - h * .8f, cx + d * h * .55f + s * .08f, cy + h * .8f, p);
                break;
            }
            case MENU: for (int i = -1; i <= 1; i++) c.drawRoundRect(new RectF(cx - h, cy + i * s * .32f - s * .07f, cx + h, cy + i * s * .32f + s * .07f), s * .07f, s * .07f, p); break;
            case MORE: for (int i = -1; i <= 1; i++) c.drawCircle(cx, cy + i * s * .36f, s * .1f, p); break;
            case BOLT: c.drawPath(bolt(cx, cy, s * 1.2f), p); break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float r = i % 2 == 0 ? h : h * .45f, x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close(); c.drawPath(path, p); break;
            case LOCK: case UNLOCK:
                c.drawRoundRect(new RectF(cx - h * .8f, cy - h * .1f, cx + h * .8f, cy + h), s * .1f, s * .1f, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * .13f);
                float lift = icon == UNLOCK ? s * .14f : 0;
                c.drawArc(new RectF(cx - h * .5f, cy - h - lift, cx + h * .5f, cy + h * .2f - lift), 180, 180, false, p);
                break;
            case SEARCH:
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * .14f);
                c.drawCircle(cx - s * .1f, cy - s * .1f, s * .3f, p);
                c.drawLine(cx + s * .12f, cy + s * .12f, cx + h, cy + h, p); break;
            default: break;
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Fond clair : blanc vers bleu ciel, avec deux éclairs discrets. */
    public static final class Backdrop extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas c) {
            float w = getBounds().width(), h = getBounds().height();
            p.setShader(new LinearGradient(0, 0, w * .3f, h, new int[]{0xFFF7FCFF, 0xFFD9F0FF, 0xFFA9DCFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            p.setColor(0x2614A8FF);
            c.drawPath(bolt(w * .86f, h * .2f, h * .34f), p);
            c.drawPath(bolt(w * .1f, h * .78f, h * .26f), p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    /** Bouton en relief avec voyant. Le texte s'ajuste toujours à la place disponible. */
    public static class Pad extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String text, sub = "";
        private int color = WHITE, ink = INK, icon, led;
        private float textSize = 17;
        private boolean left;

        public Pad(Context c, String text) {
            super(c);
            this.text = text;
            setClickable(true);
        }

        public Pad text(String s) { if (!s.equals(text)) { text = s; invalidate(); } return this; }
        public Pad sub(String s) { if (!s.equals(sub)) { sub = s; invalidate(); } return this; }
        public Pad icon(int i) { if (i != icon) { icon = i; invalidate(); } return this; }
        public Pad size(float dps) { textSize = dps; invalidate(); return this; }
        public Pad left() { left = true; invalidate(); return this; }
        /** led : 0 aucune, sinon sa couleur. */
        public Pad led(int c) { if (c != led) { led = c; invalidate(); } return this; }
        public Pad colors(int background, int foreground) {
            if (background != color || foreground != ink) { color = background; ink = foreground; invalidate(); }
            return this;
        }

        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

        private static int shade(int c, float f) {
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            if (f < 1) { r *= f; g *= f; b *= f; }
            else { r += (255 - r) * (f - 1); g += (255 - g) * (f - 1); b += (255 - b) * (f - 1); }
            return 0xFF000000 | r << 16 | g << 8 | b;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = dp(this, 3), r = dp(this, 12), depth = dp(this, isPressed() ? 1 : 3);
            float push = dp(this, 3) - depth;
            RectF body = new RectF(m, m + push, w - m, h - m - depth);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(color == WHITE ? 0xFF8DBBDD : shade(color, .65f));
            c.drawRoundRect(new RectF(body.left, body.top + depth, body.right, body.bottom + depth), r, r, p);
            p.setShader(new LinearGradient(0, body.top, 0, body.bottom, shade(color, color == WHITE ? 1 : 1.18f),
                color == WHITE ? 0xFFEAF5FD : color, Shader.TileMode.CLAMP));
            c.drawRoundRect(body, r, r, p);
            p.setShader(null);
            if (led != 0 && h > dp(this, 48)) {
                p.setColor(led);
                c.drawRoundRect(new RectF(w / 2 - dp(this, 10), body.top + dp(this, 6), w / 2 + dp(this, 10), body.top + dp(this, 10)), m, m, p);
            }
            float cy = body.centerY(), size = dp(this, textSize), room = body.width() - dp(this, 10);
            if (icon != NONE && text.isEmpty()) Ui.icon(c, p, icon, w / 2, cy, Math.min(body.height() * .42f, body.width() * .5f), ink);
            else if (icon != NONE) {
                Ui.icon(c, p, icon, w / 2, cy - size * .55f, size * 1.15f, ink);
                Ui.text(c, p, text, w / 2, cy + size * .75f, size * .8f, room, ink, Paint.Align.CENTER);
            } else {
                float x = left ? body.left + dp(this, 12) : w / 2;
                Paint.Align align = left ? Paint.Align.LEFT : Paint.Align.CENTER;
                if (sub.isEmpty()) Ui.text(c, p, text, x, cy, size, room, ink, align);
                else {
                    Ui.text(c, p, text, x, cy - size * .42f, size, room, ink, align);
                    Ui.text(c, p, sub, x, cy + size * .68f, size * .68f, room, (ink & 0xFFFFFF) | 0xB0000000, align);
                }
            }
        }
    }

    /** Potentiomètre métal : glisser vers le haut ou le bas. */
    public static final class Knob extends View {
        public interface Listener { void onValue(int v); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int min, max;
        private final String name;
        private final Listener listener;
        private int value, start;
        private float startY;

        public Knob(Context c, String name, int min, int max, int value, Listener l) {
            super(c);
            this.name = name; this.min = min; this.max = max; listener = l;
            this.value = Math.max(min, Math.min(max, value));
        }

        public void set(int v) {
            int n = Math.max(min, Math.min(max, v));
            if (n != value) { value = n; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), label = Math.min(dp(this, 14), h * .18f);
            float cx = w / 2, cy = (h - label) / 2, r = Math.min(w, h - label) * .42f;
            RectF ring = new RectF(cx - r, cy - r, cx + r, cy + r);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(r * .12f);
            p.setColor(LINE);
            c.drawArc(ring, 135, 270, false, p);
            float sweep = 270f * (value - min) / Math.max(1, max - min);
            p.setColor(SKY);
            c.drawArc(ring, 135, sweep, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x330B2A45);
            c.drawCircle(cx, cy + r * .12f, r * .76f, p);
            p.setShader(new RadialGradient(cx - r * .25f, cy - r * .3f, r * 1.2f, new int[]{0xFFFFFFFF, 0xFFD5DEE6, 0xFF8FA1B1}, null, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * .76f, p);
            p.setShader(null);
            double a = Math.toRadians(135 + sweep);
            p.setColor(DEEP);
            p.setStrokeWidth(r * .13f);
            c.drawLine(cx + (float) Math.cos(a) * r * .3f, cy + (float) Math.sin(a) * r * .3f,
                cx + (float) Math.cos(a) * r * .64f, cy + (float) Math.sin(a) * r * .64f, p);
            text(c, p, name, cx, h - label * .6f, label * .9f, w, INK, Paint.Align.CENTER);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                startY = e.getY(); start = value;
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                int before = value;
                set(start + Math.round((startY - e.getY()) / dp(this, 160) * (max - min)));
                if (value != before) listener.onValue(value);
            }
            return true;
        }
    }

    /** Fader vertical avec vu-mètre à segments. */
    public static final class Fader extends View {
        public interface Listener { void onValue(float v); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Listener listener;
        private float value, level;
        private final float max;

        public Fader(Context c, float max, float value, Listener l) {
            super(c);
            this.max = max; this.value = value; listener = l;
        }

        public void level(float v) { if (Math.abs(v - level) > .01f) { level = v; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), pad = dp(this, 14), span = h - 2 * pad;
            int segments = 18, lit = Math.round(level * segments);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < segments; i++) {
                float y = pad + span - (i + 1) * span / segments;
                p.setColor(i >= lit ? 0xFFD6E8F5 : i > 14 ? RED : i > 11 ? FLASH : GREEN);
                c.drawRect(w * .68f, y + 2, w * .9f, y + span / segments - 1, p);
            }
            float x = w * .32f, y = pad + span * (1 - value / max);
            p.setColor(0xFF9DBFD9);
            c.drawRoundRect(new RectF(x - dp(this, 3), pad, x + dp(this, 3), pad + span), 6, 6, p);
            RectF cap = new RectF(x - w * .24f, y - pad * .8f, x + w * .24f, y + pad * .8f);
            p.setColor(0x440B2A45);
            c.drawRoundRect(new RectF(cap.left, cap.top + 5, cap.right, cap.bottom + 5), 10, 10, p);
            p.setShader(new LinearGradient(0, cap.top, 0, cap.bottom, new int[]{0xFFFFFFFF, 0xFFC3D0DC, 0xFFEFF4F8}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(cap, 10, 10, p);
            p.setShader(null);
            p.setColor(DEEP);
            c.drawRect(cap.left + 4, y - 2, cap.right - 4, y + 2, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
                float pad = dp(this, 14);
                value = Math.max(0, Math.min(1, 1 - (e.getY() - pad) / Math.max(1, getHeight() - 2 * pad))) * max;
                listener.onValue(value);
                invalidate();
            }
            return true;
        }
    }

    /** Écran central : tempo, section, temps de la mesure, spectre par instrument et éclair sur le 1er temps. */
    public static final class Display extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] levels = new float[Kit.CHANNELS + 1];
        private String state = "", info = "", bar = "";
        private int bpm = 100, beat = -1, beats = 4;

        public Display(Context c) { super(c); }

        public void show(int bpm, String state, String info, String bar, int beat, int beats, float[] now) {
            this.bpm = bpm; this.state = state; this.info = info; this.bar = bar; this.beat = beat; this.beats = beats;
            System.arraycopy(now, 0, levels, 0, levels.length);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = dp(this, 3), r = dp(this, 16), x = dp(this, 16);
            RectF box = new RectF(m, m, w - m, h - m);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFB7C9D8);
            c.drawRoundRect(box, r, r, p);
            box.inset(m, m);
            p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0B3A63, SCREEN, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, r, r, p);
            p.setShader(null);
            boolean flash = beat == 0;
            p.setColor(flash ? FLASH : 0x33FFD02E);
            c.drawPath(bolt(w - x - dp(this, 12), h * .24f, h * .34f), p);
            text(c, p, "" + bpm, x, h * .29f, h * .36f, w * .34f, WHITE, Paint.Align.LEFT);
            text(c, p, "BPM", x, h * .53f, h * .09f, 0, CYAN, Paint.Align.LEFT);
            text(c, p, state, w * .42f, h * .2f, h * .14f, w * .42f, WHITE, Paint.Align.LEFT);
            text(c, p, bar, w * .42f, h * .37f, h * .11f, w * .42f, FLASH, Paint.Align.LEFT);
            text(c, p, info, w * .42f, h * .53f, h * .09f, w * .52f, CYAN, Paint.Align.LEFT);
            float span = w - 2 * x, step = span / Kit.CHANNELS;
            for (int i = 0; i < Kit.CHANNELS; i++) for (int s = 0; s < 6; s++) {
                p.setColor(levels[i] * 6 > s + .3f ? (s > 4 ? FLASH : CYAN) : 0x22FFFFFF);
                float top = h * .82f - (s + 1) * h * .034f;
                c.drawRect(x + i * step + 2, top + 2, x + (i + 1) * step - 2, top + h * .034f, p);
            }
            float cell = span / Math.max(1, beats);
            for (int i = 0; i < beats; i++) {
                p.setColor(i == beat ? (i == 0 ? FLASH : WHITE) : 0x33FFFFFF);
                c.drawRoundRect(new RectF(x + i * cell + 3, h * .86f, x + (i + 1) * cell - 3, h * .92f), 6, 6, p);
            }
        }
    }

    /** Grille 16 pas, une ligne par instrument. */
    public static final class Grid extends View {
        public interface Listener { void onCell(int row, int step, boolean strength); }
        public interface Source { int velocity(int row, int step); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<String> names;
        private final Source source;
        private float downX, downY;

        public Grid(Context c, List<String> names, Source source, Listener l) {
            super(c);
            this.names = names; this.source = source;
            setOnClickListener(v -> report(l, false));
            setOnLongClickListener(v -> { report(l, true); return true; });
        }

        private float label() { return dp(this, 74); }

        private void report(Listener l, boolean strength) {
            int row = (int) (downY / dp(this, 40)), step = (int) ((downX - label()) / ((getWidth() - label()) / 16));
            if (row >= 0 && row < names.size() && step >= 0 && step < 16 && downX >= label()) { l.onCell(row, step, strength); invalidate(); }
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(dp(this, 40) * names.size()));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
            return super.onTouchEvent(e);
        }

        @Override protected void onDraw(Canvas c) {
            float rowH = dp(this, 40), x0 = label(), cell = (getWidth() - x0) / 16, gap = dp(this, 1);
            for (int r = 0; r < names.size(); r++) {
                float y = r * rowH;
                text(c, p, names.get(r), dp(this, 6), y + rowH / 2, dp(this, 12), x0 - dp(this, 8), INK, Paint.Align.LEFT);
                for (int s = 0; s < 16; s++) {
                    int v = source.velocity(r, s);
                    p.setColor(v == 0 ? (s / 4 % 2 == 0 ? WHITE : 0xFFD5EBFA) : v < 65 ? 0xFF9ADBFF : v < 105 ? SKY : DEEP);
                    c.drawRoundRect(new RectF(x0 + s * cell + gap, y + gap * 2, x0 + (s + 1) * cell - gap, y + rowH - gap * 2), 6, 6, p);
                }
            }
        }
    }
}

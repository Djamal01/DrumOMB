package mg.onemanband;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.List;

/** Matériel de RAONA : émail bleu ciel, aluminium, vis, touches, potentiomètres, footswitches. */
public final class Ui {
    public static final int INK = 0xFF0B2A45, SOFT = 0xFF56748F, SKY = 0xFF0FA3F5, DEEP = 0xFF0867BE, WHITE = 0xFFFFFFFF,
        FLASH = 0xFFFFC928, GREEN = 0xFF14C486, RED = 0xFFF2455A, CYAN = 0xFF86E6FF, LINE = 0xFFB4CCE0, ALU = 0xFFE7EEF4;

    public static final int NONE = 0, PLAY = 1, STOP = 2, PREV = 3, NEXT = 4, MENU = 5, LOCK = 6, MORE = 7, STAR = 8, BOLT = 9,
        UNLOCK = 10, SEARCH = 11, PLUS = 12, DRUM = 13, CYMBAL = 14, SONG = 15, FADERS = 16, GRID = 17, IMPORT = 18, BACK = 19,
        GEAR = 20, LIST = 21, MAP = 22, SAVE = 23;

    private static final Typeface BOLD = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    static float dp(View v, float d) { return d * v.getResources().getDisplayMetrics().density; }

    static void text(Canvas c, Paint p, String s, float x, float y, float size, float max, int color, Paint.Align align) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextAlign(align);
        p.setTypeface(BOLD);
        p.setTextSize(size);
        float w = p.measureText(s);
        if (max > 0 && w > max) {
            // Réduit jusqu'à 70 %, puis coupe avec des points.
            p.setTextSize(size * Math.max(.7f, max / w));
            if (p.measureText(s) > max) {
                while (s.length() > 1 && p.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
                s += "…";
            }
        }
        c.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p);
    }

    static Path bolt(float cx, float cy, float h) {
        float[] q = {.12f, -.5f, -.3f, .08f, -.04f, .08f, -.14f, .5f, .3f, -.1f, .03f, -.1f};
        Path path = new Path();
        path.moveTo(cx + q[0] * h, cy + q[1] * h);
        for (int i = 2; i < q.length; i += 2) path.lineTo(cx + q[i] * h, cy + q[i + 1] * h);
        path.close();
        return path;
    }

    static void cymbal(Canvas c, Paint p, float cx, float cy, float r) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new SweepGradient(cx, cy, new int[]{0xFFFFE29A, 0xFFCF9A28, 0xFFF6CE66, 0xFFCF9A28, 0xFFFFE29A}, null));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * .04f);
        p.setColor(0x665A3D00);
        for (float f : new float[]{.82f, .66f, .5f}) c.drawCircle(cx, cy, r * f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFE9AE);
        c.drawCircle(cx, cy, r * .3f, p);
        p.setColor(INK);
        c.drawCircle(cx, cy, r * .08f, p);
    }

    static void screw(Canvas c, Paint p, float cx, float cy, float r, float angle) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0x55001B33);
        c.drawCircle(cx, cy + r * .25f, r * 1.12f, p);
        p.setShader(new RadialGradient(cx - r * .35f, cy - r * .4f, r * 1.6f, new int[]{0xFFFFFFFF, 0xFFB9C4CE, 0xFF65737F}, null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setColor(0xFF45525E);
        p.setStrokeWidth(r * .24f);
        p.setStrokeCap(Paint.Cap.ROUND);
        float dx = (float) Math.cos(angle) * r * .62f, dy = (float) Math.sin(angle) * r * .62f;
        c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p);
        c.drawLine(cx + dy, cy - dx, cx - dy, cy + dx, p);
    }

    static void icon(Canvas c, Paint p, int icon, float cx, float cy, float s, int color) {
        p.setShader(null);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path path = new Path();
        float h = s / 2, t = s * .11f;
        switch (icon) {
            case PLAY: path.moveTo(cx - h * .65f, cy - h * .9f); path.lineTo(cx + h * .9f, cy); path.lineTo(cx - h * .65f, cy + h * .9f); path.close(); c.drawPath(path, p); break;
            case STOP: c.drawRect(cx - h * .7f, cy - h * .7f, cx + h * .7f, cy + h * .7f, p); break;
            case PREV: case NEXT: {
                float d = icon == NEXT ? 1 : -1;
                path.moveTo(cx - d * h, cy - h * .8f); path.lineTo(cx + d * h * .35f, cy); path.lineTo(cx - d * h, cy + h * .8f); path.close();
                c.drawPath(path, p);
                c.drawRect(cx + d * h * .55f - s * .08f, cy - h * .8f, cx + d * h * .55f + s * .08f, cy + h * .8f, p);
                break;
            }
            case MENU: for (int i = -1; i <= 1; i++) c.drawRect(cx - h, cy + i * s * .32f - t / 2, cx + h - (i == 0 ? s * .3f : 0), cy + i * s * .32f + t / 2, p); break;
            case MORE: for (int i = -1; i <= 1; i++) c.drawCircle(cx, cy + i * s * .36f, s * .09f, p); break;
            case BOLT: c.drawPath(bolt(cx, cy, s * 1.2f), p); break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float r = i % 2 == 0 ? h : h * .45f, x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close(); c.drawPath(path, p); break;
            case CYMBAL: cymbal(c, p, cx, cy, h); break;
            default:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(t);
                if (icon == LOCK || icon == UNLOCK) {
                    p.setStyle(Paint.Style.FILL);
                    c.drawRect(cx - h * .75f, cy - h * .05f, cx + h * .75f, cy + h, p);
                    p.setStyle(Paint.Style.STROKE);
                    float lift = icon == UNLOCK ? s * .15f : 0;
                    c.drawArc(new RectF(cx - h * .5f, cy - h - lift, cx + h * .5f, cy + h * .2f - lift), 180, 180, false, p);
                } else if (icon == SEARCH) {
                    c.drawCircle(cx - s * .1f, cy - s * .1f, s * .3f, p); c.drawLine(cx + s * .13f, cy + s * .13f, cx + h, cy + h, p);
                } else if (icon == PLUS) { c.drawLine(cx - h, cy, cx + h, cy, p); c.drawLine(cx, cy - h, cx, cy + h, p);
                } else if (icon == BACK) { c.drawLine(cx - h, cy, cx + h, cy, p); c.drawLine(cx - h, cy, cx - h * .2f, cy - h * .7f, p); c.drawLine(cx - h, cy, cx - h * .2f, cy + h * .7f, p);
                } else if (icon == DRUM) {
                    c.drawOval(new RectF(cx - h, cy - h * .45f, cx + h, cy + h * .15f), p);
                    c.drawLine(cx - h, cy - h * .15f, cx - h, cy + h * .65f, p); c.drawLine(cx + h, cy - h * .15f, cx + h, cy + h * .65f, p);
                    c.drawArc(new RectF(cx - h, cy + h * .35f, cx + h, cy + h * .95f), 0, 180, false, p);
                    c.drawLine(cx - h * .9f, cy - h, cx - h * .1f, cy - h * .3f, p); c.drawLine(cx + h * .9f, cy - h, cx + h * .1f, cy - h * .3f, p);
                } else if (icon == SONG) {
                    c.drawCircle(cx - h * .5f, cy + h * .6f, h * .3f, p); c.drawCircle(cx + h * .6f, cy + h * .4f, h * .3f, p);
                    c.drawLine(cx - h * .2f, cy + h * .6f, cx - h * .2f, cy - h * .7f, p); c.drawLine(cx + h * .9f, cy + h * .4f, cx + h * .9f, cy - h * .9f, p);
                    c.drawLine(cx - h * .2f, cy - h * .7f, cx + h * .9f, cy - h * .9f, p);
                } else if (icon == FADERS) {
                    for (int i = -1; i <= 1; i++) {
                        float x = cx + i * s * .36f, knob = cy + i * i * s * .18f - (i == 0 ? s * .2f : 0);
                        c.drawLine(x, cy - h, x, cy + h, p); c.drawLine(x - s * .11f, knob, x + s * .11f, knob, p);
                    }
                } else if (icon == GRID) {
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 9; i++) {
                        float x = cx - h + (i % 3) * s * .36f, y = cy - h + (i / 3) * s * .36f;
                        p.setAlpha(i % 4 == 0 ? 255 : 110);
                        c.drawRect(x, y, x + s * .28f, y + s * .28f, p);
                    }
                    p.setAlpha(255);
                } else if (icon == IMPORT || icon == SAVE) {
                    float d = icon == IMPORT ? 1 : -1;
                    c.drawLine(cx, cy - h * .9f, cx, cy + h * .35f, p);
                    float tip = icon == IMPORT ? cy + h * .35f : cy - h * .9f;
                    c.drawLine(cx, tip, cx - h * .45f, tip - d * h * .45f, p); c.drawLine(cx, tip, cx + h * .45f, tip - d * h * .45f, p);
                    c.drawLine(cx - h, cy + h * .85f, cx + h, cy + h * .85f, p);
                } else if (icon == GEAR) {
                    c.drawCircle(cx, cy, h * .55f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        c.drawLine(cx + (float) Math.cos(a) * h * .65f, cy + (float) Math.sin(a) * h * .65f, cx + (float) Math.cos(a) * h, cy + (float) Math.sin(a) * h, p);
                    }
                } else if (icon == LIST) {
                    for (int i = -1; i <= 1; i++) { c.drawPoint(cx - h, cy + i * s * .32f, p); c.drawLine(cx - h * .5f, cy + i * s * .32f, cx + h, cy + i * s * .32f, p); }
                } else if (icon == MAP) {
                    c.drawLine(cx - h, cy - h * .5f, cx + h * .6f, cy - h * .5f, p); c.drawLine(cx + h * .6f, cy - h * .5f, cx + h * .2f, cy - h * .9f, p);
                    c.drawLine(cx + h, cy + h * .5f, cx - h * .6f, cy + h * .5f, p); c.drawLine(cx - h * .6f, cy + h * .5f, cx - h * .2f, cy + h * .9f, p);
                }
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Plaque : émail bleu (live) ou aluminium brossé (navigation), avec quatre vis. */
    public static final class Plate extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean enamel, screws;
        private final float d;

        public Plate(Context c, boolean enamel, boolean screws) {
            this.enamel = enamel; this.screws = screws;
            d = c.getResources().getDisplayMetrics().density;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height(), r = enamel ? 22 * d : 10 * d;
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            c.save();
            c.translate(b.left, b.top);
            p.setColor(enamel ? 0xFF0A4F8C : 0xFF9DB1C3);
            c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
            p.setShader(new LinearGradient(0, 0, w * .4f, h, enamel ? new int[]{0xFF52C8FF, 0xFF13A0F0, 0xFF0B7DD1} : new int[]{0xFFF8FAFC, 0xFFE3EBF2, 0xFFD3DFE9}, null, Shader.TileMode.CLAMP));
            RectF face = new RectF(d * 2, d * 2, w - d * 2, h - d * 3);
            c.drawRoundRect(face, r - d * 2, r - d * 2, p);
            p.setShader(null);
            // Brossage
            p.setStrokeWidth(1);
            for (float y = r; y < h - r; y += d * 3) {
                p.setColor(((int) (y / d) % 9) < 4 ? 0x14FFFFFF : 0x08000000);
                c.drawLine(d * 4, y, w - d * 4, y, p);
            }
            if (enamel) {
                p.setColor(0x24FFFFFF);
                c.drawPath(bolt(w * .84f, h * .56f, h * .26f), p);
            }
            if (screws) {
                float s = 6 * d, m = 14 * d;
                screw(c, p, m, m, s, .5f); screw(c, p, w - m, m, s, 1.9f);
                screw(c, p, m, h - m, s, 2.6f); screw(c, p, w - m, h - m, s, .1f);
            }
            c.restore();
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Touche mécanique avec voyant. instant() : réagit dès que le doigt touche. */
    public static final class Key extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String text;
        private int color = ALU, ink = INK, icon, led;
        private float size = 16;
        private boolean available = true, instant;
        private Runnable action;

        public Key(Context c, String text) { super(c); this.text = text; setClickable(true); }

        public Key text(String s) { if (!s.equals(text)) { text = s; invalidate(); } return this; }
        public Key icon(int i) { if (i != icon) { icon = i; invalidate(); } return this; }
        public Key size(float s) { size = s; invalidate(); return this; }
        public Key led(int c) { if (c != led) { led = c; invalidate(); } return this; }
        public Key available(boolean a) { if (a != available) { available = a; invalidate(); } return this; }
        public Key on(Runnable r) { action = r; setOnClickListener(v -> r.run()); return this; }
        public Key instant(Runnable r) { action = r; instant = true; return this; }
        public Key colors(int background, int foreground) {
            if (background != color || foreground != ink) { color = background; ink = foreground; invalidate(); }
            return this;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!instant) return super.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_DOWN) { setPressed(true); if (action != null) action.run(); }
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) setPressed(false);
            return true;
        }

        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = dp(this, 3), r = dp(this, 7), depth = dp(this, isPressed() ? 1 : 4);
            int face = available ? color : 0xFFC9D4DD, fg = available ? ink : 0xFF8A9CAC;
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            // logement
            p.setColor(0x40001B33);
            c.drawRoundRect(new RectF(m - 2, m - 2, w - m + 2, h - m + 2), r + 2, r + 2, p);
            RectF body = new RectF(m, m + dp(this, 4) - depth, w - m, h - m - depth);
            p.setColor(0x66000000);
            c.drawRoundRect(new RectF(body.left, body.top + depth, body.right, body.bottom + depth), r, r, p);
            p.setColor(face);
            c.drawRoundRect(body, r, r, p);
            p.setShader(new LinearGradient(0, body.top, 0, body.bottom, new int[]{0x70FFFFFF, 0x00FFFFFF, 0x1F001B33}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(body, r, r, p);
            p.setShader(null);
            boolean lamp = led != 0 && body.height() > dp(this, 34);
            if (lamp) {
                p.setColor(0x55001B33);
                c.drawCircle(w / 2, body.top + dp(this, 9), dp(this, 4), p);
                p.setColor(available ? led : 0xFF98A8B6);
                c.drawCircle(w / 2, body.top + dp(this, 9), dp(this, 3), p);
            }
            float cy = body.centerY() + (lamp ? dp(this, 4) : 0), sz = dp(this, size), room = body.width() - dp(this, 8);
            if (icon != NONE && text.isEmpty()) Ui.icon(c, p, icon, w / 2, cy, Math.min(body.height() * .42f, dp(this, 24)), fg);
            else if (icon != NONE) {
                Ui.icon(c, p, icon, w / 2, cy - sz * .55f, sz * 1.1f, fg);
                Ui.text(c, p, text, w / 2, cy + sz * .75f, sz * .75f, room, fg, Paint.Align.CENTER);
            } else Ui.text(c, p, text, w / 2, cy, sz, room, fg, Paint.Align.CENTER);
        }
    }

    /** Footswitch chromé : écrou, collerette et bouton. */
    public static final class Foot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String text;
        private int icon, lamp;
        private Runnable action, hold;

        public Foot(Context c, String text, int icon, Runnable action) {
            super(c);
            this.text = text; this.icon = icon; this.action = action;
            setClickable(true);
        }

        /** Arrêt par appui maintenu. */
        public Foot hold(Runnable r) { hold = r; setOnLongClickListener(v -> { if (hold != null) hold.run(); return true; }); return this; }

        public void show(String t, int i, int lampColor) {
            if (!t.equals(text) || i != icon || lampColor != lamp) { text = t; icon = i; lamp = lampColor; invalidate(); }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN && action != null) action.run();
            return super.onTouchEvent(e);
        }

        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), label = dp(this, 18);
            float cx = w / 2, cy = (h - label) / 2, r = Math.min(w * .44f, (h - label) * .47f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0x55001B33);
            c.drawCircle(cx, cy + r * .12f, r, p);
            Path nut = new Path();
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 8 + i * Math.PI / 4;
                float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
                if (i == 0) nut.moveTo(x, y); else nut.lineTo(x, y);
            }
            nut.close();
            p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, new int[]{0xFFFFFFFF, 0xFF8E9CA8, 0xFFDCE4EA, 0xFF707F8C}, null, Shader.TileMode.CLAMP));
            c.drawPath(nut, p);
            if (lamp != 0) { p.setShader(null); p.setColor(lamp); c.drawCircle(cx, cy, r * .76f, p); }
            float k = r * (isPressed() ? .6f : .66f);
            p.setShader(new SweepGradient(cx, cy, new int[]{0xFFF4F7F9, 0xFF97A5B1, 0xFFFFFFFF, 0xFF8897A4, 0xFFF4F7F9}, null));
            c.drawCircle(cx, cy, k, p);
            p.setShader(new RadialGradient(cx - k * .3f, cy - k * .35f, k, new int[]{0x99FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, k * .72f, p);
            Ui.icon(c, p, icon, cx, cy, r * .5f, INK);
            text(c, p, text, cx, h - label / 2, dp(this, 12), w, WHITE, Paint.Align.CENTER);
        }
    }

    /** Potentiomètre métal moleté : glisser vers le haut ou le bas. */
    public static final class Knob extends View {
        public interface Listener { void onValue(int v); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int min, max, ink;
        private final String name;
        private final Listener listener;
        private int value, start;
        private float startY;

        public Knob(Context c, String name, int min, int max, int value, int ink, Listener l) {
            super(c);
            this.name = name; this.min = min; this.max = max; this.ink = ink; listener = l;
            this.value = Math.max(min, Math.min(max, value));
        }

        public void set(int v) {
            int n = Math.max(min, Math.min(max, v));
            if (n != value) { value = n; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), label = dp(this, 14);
            float cx = w / 2, cy = (h - label) / 2, r = Math.min(w, h - label) * .46f;
            p.setStyle(Paint.Style.STROKE);
            p.setShader(null);
            p.setStrokeWidth(Math.max(2, r * .07f));
            p.setColor(ink);
            for (int i = 0; i <= 10; i++) {
                double a = Math.toRadians(135 + i * 27);
                c.drawLine(cx + (float) Math.cos(a) * r * .86f, cy + (float) Math.sin(a) * r * .86f, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55001B33);
            c.drawCircle(cx, cy + r * .1f, r * .74f, p);
            p.setColor(0xFF33424F);
            c.drawCircle(cx, cy, r * .74f, p);
            p.setStrokeWidth(Math.max(1, r * .045f));
            p.setColor(0xFF647585);
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI / 14;
                c.drawLine(cx + (float) Math.cos(a) * r * .62f, cy + (float) Math.sin(a) * r * .62f, cx + (float) Math.cos(a) * r * .73f, cy + (float) Math.sin(a) * r * .73f, p);
            }
            p.setShader(new SweepGradient(cx, cy, new int[]{0xFFF4F7F9, 0xFF9AA8B4, 0xFFFFFFFF, 0xFF8B9AA7, 0xFFF4F7F9}, null));
            c.drawCircle(cx, cy, r * .56f, p);
            p.setShader(null);
            double a = Math.toRadians(135 + 270.0 * (value - min) / Math.max(1, max - min));
            p.setColor(RED);
            p.setStrokeWidth(r * .11f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx + (float) Math.cos(a) * r * .18f, cy + (float) Math.sin(a) * r * .18f, cx + (float) Math.cos(a) * r * .68f, cy + (float) Math.sin(a) * r * .68f, p);
            text(c, p, name, cx, h - label / 2, dp(this, 11), w, ink, Paint.Align.CENTER);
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

    /** Fader avec échelle et vu-mètre. */
    public static final class Fader extends View {
        public interface Listener { void onValue(float v); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Listener listener;
        private final float max;
        private float value, level;

        public Fader(Context c, float max, float value, Listener l) { super(c); this.max = max; this.value = value; listener = l; }

        public void level(float v) { if (Math.abs(v - level) > .02f) { level = v; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), pad = dp(this, 14), span = h - 2 * pad, x = w * .4f;
            int segments = 16, lit = Math.round(level * segments);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < segments; i++) {
                float y = pad + span - (i + 1) * span / segments;
                p.setColor(i >= lit ? 0xFF29465F : i > 13 ? RED : i > 10 ? FLASH : GREEN);
                c.drawRect(w * .7f, y + 2, w * .84f, y + span / segments - 1, p);
            }
            p.setColor(0xFF7F95A8);
            for (int i = 0; i <= 6; i++) c.drawRect(w * .16f, pad + span * i / 6, x - dp(this, 7), pad + span * i / 6 + 2, p);
            p.setColor(0xFF1B3247);
            c.drawRoundRect(new RectF(x - dp(this, 3), pad, x + dp(this, 3), pad + span), 4, 4, p);
            float y = pad + span * (1 - value / max);
            RectF cap = new RectF(x - dp(this, 14), y - dp(this, 12), x + dp(this, 14), y + dp(this, 12));
            p.setColor(0x55001B33);
            c.drawRoundRect(new RectF(cap.left, cap.top + 6, cap.right, cap.bottom + 6), 6, 6, p);
            p.setShader(new LinearGradient(0, cap.top, 0, cap.bottom, new int[]{0xFFFFFFFF, 0xFF9FB0BF, 0xFFF2F6F9, 0xFF8395A5}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(cap, 6, 6, p);
            p.setShader(null);
            p.setColor(RED);
            c.drawRect(cap.left + 3, y - 2, cap.right - 3, y + 2, p);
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

    /** Tout ce que l'écran LCD affiche. */
    public static final class Info {
        public String name = "", signature = "", kit = "", state = "", next = "", bar = "", extra = "";
        public int bpm, origin, beat = -1, beats = 4, current = -1;
        public final boolean[] has = new boolean[Style.COUNT];
        public final float[] levels = new float[Kit.CHANNELS + 1];
    }

    public static final class Lcd extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public final Info info = new Info();
        private static final String[] MAP = {"IN","A","B","C","D","fA","fB","fC","fD","END"};

        public Lcd(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = dp(this, 14), span = w - 2 * x;
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFC3CFD9);
            c.drawRoundRect(new RectF(0, 0, w, h), dp(this, 12), dp(this, 12), p);
            p.setColor(0xFF10202E);
            c.drawRoundRect(new RectF(dp(this, 4), dp(this, 4), w - dp(this, 4), h - dp(this, 4)), dp(this, 9), dp(this, 9), p);
            p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0A3458, 0xFF061D33, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(dp(this, 7), dp(this, 7), w - dp(this, 7), h - dp(this, 7)), dp(this, 7), dp(this, 7), p);
            p.setShader(null);
            // Ligne 1 : rythme et signature
            text(c, p, info.name, x, h * .11f, h * .085f, span * .74f, WHITE, Paint.Align.LEFT);
            text(c, p, info.signature, w - x, h * .11f, h * .085f, span * .22f, FLASH, Paint.Align.RIGHT);
            p.setColor(0x33FFFFFF);
            c.drawRect(x, h * .175f, w - x, h * .175f + 2, p);
            // Tempo
            text(c, p, "" + info.bpm, x, h * .34f, h * .27f, span * .34f, info.beat == 0 ? FLASH : WHITE, Paint.Align.LEFT);
            text(c, p, info.bpm == info.origin ? "BPM  origine" : "BPM  (orig. " + info.origin + ")", x, h * .495f, h * .058f, span * .36f, CYAN, Paint.Align.LEFT);
            float right = x + span * .4f, room = span * .6f;
            text(c, p, info.state, right, h * .27f, h * .12f, room, GREEN, Paint.Align.LEFT);
            text(c, p, info.next, right, h * .39f, h * .08f, room, FLASH, Paint.Align.LEFT);
            text(c, p, info.bar, right, h * .495f, h * .065f, room, WHITE, Paint.Align.LEFT);
            // Kit et détails
            icon(c, p, DRUM, x + h * .035f, h * .595f, h * .065f, CYAN);
            text(c, p, info.kit, x + h * .095f, h * .595f, h * .062f, span * .5f, CYAN, Paint.Align.LEFT);
            text(c, p, info.extra, w - x, h * .595f, h * .058f, span * .4f, CYAN, Paint.Align.RIGHT);
            // Sections présentes dans le style
            float cell = span / Style.COUNT;
            for (int i = 0; i < Style.COUNT; i++) {
                RectF r = new RectF(x + i * cell + 2, h * .655f, x + (i + 1) * cell - 2, h * .735f);
                p.setColor(i == info.current ? GREEN : info.has[i] ? 0x3AFFFFFF : 0x0FFFFFFF);
                c.drawRoundRect(r, 3, 3, p);
                text(c, p, MAP[i], r.centerX(), r.centerY(), h * .048f, cell - 4, info.has[i] ? WHITE : 0x55FFFFFF, Paint.Align.CENTER);
            }
            // Spectre par instrument
            float step = span / Kit.CHANNELS, seg = h * .022f;
            for (int i = 0; i < Kit.CHANNELS; i++) for (int s = 0; s < 6; s++) {
                p.setColor(info.levels[i] * 6 > s + .3f ? (s > 4 ? FLASH : CYAN) : 0x1CFFFFFF);
                float top = h * .885f - (s + 1) * seg;
                c.drawRect(x + i * step + 2, top + 2, x + (i + 1) * step - 2, top + seg, p);
            }
            float beat = span / Math.max(1, info.beats);
            for (int i = 0; i < info.beats; i++) {
                p.setColor(i == info.beat ? (i == 0 ? FLASH : WHITE) : 0x2AFFFFFF);
                c.drawRect(x + i * beat + 3, h * .91f, x + (i + 1) * beat - 3, h * .945f, p);
            }
        }
    }

    /** Onglets avec icône ; l'onglet actif se raccorde au panneau du dessous. */
    public static final class Tabs extends View {
        public interface Listener { void onTab(int i); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String[] names;
        private final int[] icons;
        private int selected;

        public Tabs(Context c, String[] names, int[] icons, int selected, Listener l) {
            super(c);
            this.names = names; this.icons = icons; this.selected = selected;
            setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) l.onTab(Math.max(0, Math.min(names.length - 1, (int) (e.getX() * names.length / Math.max(1, getWidth())))));
                return true;
            });
        }

        public void select(int i) { if (i != selected) { selected = i; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cell = w / names.length, r = dp(this, 9);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFC5D7E6);
            c.drawRect(0, 0, w, h, p);
            p.setColor(SKY);
            c.drawRect(0, h - dp(this, 3), w, h, p);
            for (int i = 0; i < names.length; i++) {
                boolean on = i == selected;
                float x = i * cell;
                if (on) {
                    p.setColor(SKY);
                    c.drawRoundRect(new RectF(x + 2, dp(this, 2), x + cell - 2, h + r), r, r, p);
                    p.setColor(WHITE);
                    c.drawRoundRect(new RectF(x + 2, dp(this, 5), x + cell - 2, h + r), r, r, p);
                } else if (i > 0 && i - 1 != selected) {
                    p.setColor(0xFF9DB6CB);
                    c.drawRect(x, h * .25f, x + 2, h * .75f, p);
                }
                boolean caption = h > dp(this, 40);
                if (icons != null) icon(c, p, icons[i], x + cell / 2, caption ? h * .38f : h / 2, dp(this, 19), on ? DEEP : SOFT);
                if (icons == null) text(c, p, names[i], x + cell / 2, h / 2, dp(this, 13), cell - 8, on ? DEEP : SOFT, Paint.Align.CENTER);
                else if (caption) text(c, p, names[i], x + cell / 2, h * .76f, dp(this, 11), cell - 6, on ? DEEP : SOFT, Paint.Align.CENTER);
            }
        }
    }

    /** Ligne de liste plate : écouter à gauche, titre au centre, favori et menu à droite. */
    public static final class Item extends View {
        public interface Listener { void onZone(int zone); }
        public static final int LISTEN = 0, OPEN = 1, STAR_ZONE = 2, MENU_ZONE = 3;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String title, detail, side;
        private final boolean listen, star, favorite, current, playing;
        private float downX;

        public Item(Context c, String title, String detail, String side, boolean listen, boolean star, boolean favorite, boolean current, boolean playing, Listener l) {
            super(c);
            this.title = title; this.detail = detail; this.side = side; this.listen = listen; this.star = star;
            this.favorite = favorite; this.current = current; this.playing = playing;
            setOnClickListener(v -> {
                float x = downX, w = getWidth(), z = dp(this, 40);
                l.onZone(listen && x < dp(this, 52) ? LISTEN : x > w - z ? MENU_ZONE : star && x > w - 2 * z ? STAR_ZONE : OPEN);
            });
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downX = e.getX();
            return super.onTouchEvent(e);
        }

        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), z = dp(this, 40), x = dp(this, listen ? 56 : 14);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(isPressed() ? 0xFFD6EEFF : current ? 0xFFE3F4FF : WHITE);
            c.drawRect(0, 0, w, h, p);
            if (current) { p.setColor(SKY); c.drawRect(0, 0, dp(this, 4), h, p); }
            p.setColor(0xFFD5E2ED);
            c.drawRect(x, h - 2, w, h, p);
            if (listen) {
                p.setColor(playing ? GREEN : 0xFFE7EEF4);
                c.drawCircle(dp(this, 30), h / 2, dp(this, 17), p);
                icon(c, p, playing ? STOP : PLAY, dp(this, 30), h / 2, dp(this, 14), playing ? WHITE : DEEP);
            }
            float right = w - z * (star ? 2 : 1) - dp(this, 4), sideWidth = side.isEmpty() ? 0 : dp(this, 46), room = right - sideWidth - x;
            text(c, p, title, x, h * .36f, dp(this, 16), room, INK, Paint.Align.LEFT);
            text(c, p, detail, x, h * .69f, dp(this, 12), room, SOFT, Paint.Align.LEFT);
            if (!side.isEmpty()) text(c, p, side, right, h / 2, dp(this, 20), sideWidth, DEEP, Paint.Align.RIGHT);
            if (star) icon(c, p, STAR, w - z * 1.5f, h / 2, dp(this, 17), favorite ? FLASH : 0xFFC3D2DF);
            icon(c, p, MORE, w - z / 2, h / 2, dp(this, 17), SOFT);
        }
    }

    /** Réglage à interrupteur. */
    public static final class Switch extends View {
        public interface Listener { void onSwitch(boolean on); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;
        private boolean on;

        public Switch(Context c, String name, boolean initial, Listener l) {
            super(c);
            this.name = name; on = initial;
            setOnClickListener(v -> { on = !on; invalidate(); l.onSwitch(on); });
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = dp(this, 11);
            text(c, p, name, dp(this, 4), h / 2, dp(this, 15), w - dp(this, 70), INK, Paint.Align.LEFT);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? SKY : 0xFFB8C7D4);
            c.drawRoundRect(new RectF(w - dp(this, 58), h / 2 - r, w - dp(this, 8), h / 2 + r), r, r, p);
            float x = on ? w - dp(this, 20) : w - dp(this, 46);
            p.setShader(new RadialGradient(x - r / 3, h / 2 - r / 3, r * 1.6f, 0xFFFFFFFF, 0xFF98A9B8, Shader.TileMode.CLAMP));
            c.drawCircle(x, h / 2, r + dp(this, 2), p);
            p.setShader(null);
            p.setColor(0xFFD5E2ED);
            c.drawRect(0, h - 2, w, h, p);
        }
    }

    /** Barre du haut : menu, logo cymbale et nom. */
    public static final class Brand extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int ink;
        public Brand(Context c, int ink) { super(c); this.ink = ink; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(h * .36f, dp(this, 15));
            p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
            p.setTextSize(dp(this, 23));
            p.setLetterSpacing(.12f);
            float tw = p.measureText("RAONA"), x = (w - tw - r * 2 - dp(this, 8)) / 2;
            cymbal(c, p, x + r, h / 2, r);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(ink);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText("RAONA", x + r * 2 + dp(this, 8), h / 2 - (p.ascent() + p.descent()) / 2, p);
        }
    }

    /** Racine : tiroir par glissement depuis le bord gauche, réglages rapides depuis le haut. */
    public static final class Root extends FrameLayout {
        private final Runnable fromLeft, fromTop;
        private float x, y;
        private int edge;

        public Root(Context c, Runnable fromLeft, Runnable fromTop) { super(c); this.fromLeft = fromLeft; this.fromTop = fromTop; }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                x = e.getX(); y = e.getY();
                edge = x < dp(this, 24) ? 1 : y < dp(this, 56) ? 2 : 0;
            } else if (e.getAction() == MotionEvent.ACTION_MOVE && edge != 0) {
                float dx = e.getX() - x, dy = e.getY() - y;
                if (edge == 1 && dx > dp(this, 40) && dx > Math.abs(dy)) { edge = 0; fromLeft.run(); return true; }
                if (edge == 2 && dy > dp(this, 40) && dy > Math.abs(dx) && fromTop != null) { edge = 0; fromTop.run(); return true; }
            }
            return false;
        }
    }

    /** Sélecteur à crans : une rainure et une pièce de métal sur le choix actif. */
    public static final class Segment extends View {
        public interface Listener { void onPick(int i); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String[] names;
        private int selected;

        public Segment(Context c, String[] names, int initial, Listener l) {
            super(c);
            this.names = names; selected = initial;
            setClickable(true);
            setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    selected = Math.max(0, Math.min(names.length - 1, (int) (e.getX() * names.length / Math.max(1, getWidth()))));
                    invalidate();
                    l.onPick(selected);
                }
                return false;
            });
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cell = (w - dp(this, 6)) / names.length, r = dp(this, 8);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFB8C9D8);
            c.drawRoundRect(new RectF(0, dp(this, 3), w, h - dp(this, 3)), r, r, p);
            for (int i = 0; i < names.length; i++) {
                float x = dp(this, 3) + i * cell;
                if (i == selected) {
                    RectF cap = new RectF(x, dp(this, 6), x + cell, h - dp(this, 6));
                    p.setShader(new LinearGradient(0, cap.top, 0, cap.bottom, 0xFFFFFFFF, 0xFFD3E0EA, Shader.TileMode.CLAMP));
                    c.drawRoundRect(cap, r - 2, r - 2, p);
                    p.setShader(null);
                    p.setColor(SKY);
                    c.drawRect(cap.centerX() - dp(this, 9), cap.bottom - dp(this, 5), cap.centerX() + dp(this, 9), cap.bottom - dp(this, 2), p);
                }
                text(c, p, names[i], x + cell / 2, h / 2 - dp(this, 1), dp(this, 13), cell - 6, i == selected ? INK : SOFT, Paint.Align.CENTER);
            }
        }
    }

    /** Ligne plate avec icône : tiroir et pédalier. */
    public static final class Row extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String title, detail;
        private final int icon;

        public Row(Context c, int icon, String title, String detail, Runnable action) {
            super(c);
            this.icon = icon; this.title = title; this.detail = detail;
            setOnClickListener(v -> action.run());
        }

        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = dp(this, icon == NONE ? 4 : 46);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            if (isPressed()) { p.setColor(0x330FA3F5); c.drawRect(0, 0, w, h, p); }
            p.setColor(0x33708AA3);
            c.drawRect(x, h - 2, w, h, p);
            if (icon != NONE) icon(c, p, icon, dp(this, 20), h / 2, dp(this, 18), DEEP);
            text(c, p, title, x, detail.isEmpty() ? h / 2 : h * .36f, dp(this, 16), w - x - 4, INK, Paint.Align.LEFT);
            if (!detail.isEmpty()) text(c, p, detail, x, h * .7f, dp(this, 12), w - x - 4, SOFT, Paint.Align.LEFT);
        }
    }

    /** Cadre d'une tranche de mixage. */
    public static final class Strip extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final boolean dark;

        public Strip(Context c, boolean dark) { this.dark = dark; d = c.getResources().getDisplayMetrics().density; }

        @Override public void draw(Canvas c) {
            RectF r = new RectF(getBounds());
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark ? 0xFF1C3A55 : 0xFF8FA6BA);
            c.drawRoundRect(r, 10 * d, 10 * d, p);
            r.inset(2 * d, 2 * d);
            p.setShader(new LinearGradient(r.left, 0, r.right, 0, dark ? new int[]{0xFFD5E0EA, 0xFFEEF3F7, 0xFFC9D6E1} : new int[]{0xFFEAF0F5, 0xFFFFFFFF, 0xFFE2EAF1}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, 8 * d, 8 * d, p);
            p.setShader(null);
            screw(c, p, r.left + 8 * d, r.bottom - 8 * d, 3.5f * d, .7f);
            screw(c, p, r.right - 8 * d, r.bottom - 8 * d, 3.5f * d, 2.2f);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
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

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(dp(this, 40) * names.size())); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
            return super.onTouchEvent(e);
        }

        @Override protected void onDraw(Canvas c) {
            float rowH = dp(this, 40), x0 = label(), cell = (getWidth() - x0) / 16, gap = dp(this, 1);
            for (int r = 0; r < names.size(); r++) {
                float y = r * rowH;
                p.setShader(null);
                p.setColor(0xFFD5E2ED);
                c.drawRect(0, y + rowH - 1, getWidth(), y + rowH, p);
                text(c, p, names.get(r), dp(this, 4), y + rowH / 2, dp(this, 12), x0 - dp(this, 8), INK, Paint.Align.LEFT);
                for (int s = 0; s < 16; s++) {
                    int v = source.velocity(r, s);
                    p.setColor(v == 0 ? (s / 4 % 2 == 0 ? 0xFFDCE6EF : 0xFFC9D8E5) : v < 65 ? 0xFF8FD6FF : v < 105 ? SKY : DEEP);
                    c.drawRoundRect(new RectF(x0 + s * cell + gap, y + gap * 3, x0 + (s + 1) * cell - gap, y + rowH - gap * 3), 4, 4, p);
                }
            }
        }
    }
}

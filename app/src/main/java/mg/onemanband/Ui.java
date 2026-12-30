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
    public static final int INK = 0xFF2C2822, SOFT = 0xFF746B5A, SKY = 0xFF4F7D86, DEEP = 0xFF2E5660, WHITE = 0xFFFBF6E9,
        FLASH = 0xFFD6A23E, GREEN = 0xFF77914A, RED = 0xFFB1503A, CYAN = 0xFFE9B85A, LINE = 0xFFC6B898, ALU = 0xFFEBE2CC;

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
        p.setShader(new RadialGradient(cx - r * .35f, cy - r * .4f, r * 1.6f, new int[]{0xFFF6E3AE, 0xFFC29F54, 0xFF75592A}, null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setColor(0xFF5C4A25);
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
            p.setColor(enamel ? 0xFF2E5159 : 0xFFB0A281);
            c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
            p.setShader(new LinearGradient(0, 0, w * .4f, h, enamel ? new int[]{0xFF86A9A8, 0xFF5B8890, 0xFF44707A} : new int[]{0xFFF7F2E4, 0xFFEBE3CE, 0xFFDCD0B3}, null, Shader.TileMode.CLAMP));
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
            // Usure : éclats et poussière, toujours aux mêmes endroits.
            java.util.Random wear = new java.util.Random(7);
            for (int i = 0; i < 260; i++) {
                float x = wear.nextFloat() * w, y = wear.nextFloat() * h, edge = Math.min(Math.min(x, w - x), Math.min(y, h - y));
                p.setColor(edge < 14 * d ? 0x403A2A10 : enamel ? 0x1CF5E9C8 : 0x123A2A10);
                c.drawCircle(x, y, (wear.nextFloat() * (edge < 14 * d ? 1.8f : .9f) + .3f) * d, p);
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
            int face = available ? color : 0xFFD2C9B5, fg = available ? ink : 0xFF9B917B;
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
                p.setColor(available ? led : 0xFFA89E88);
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
            p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, new int[]{0xFFFFFFFF, 0xFFA0967F, 0xFFE4DBC5, 0xFF7D7361}, null, Shader.TileMode.CLAMP));
            c.drawPath(nut, p);
            if (lamp != 0) { p.setShader(null); p.setColor(lamp); c.drawCircle(cx, cy, r * .76f, p); }
            float k = r * (isPressed() ? .6f : .66f);
            p.setShader(new SweepGradient(cx, cy, new int[]{0xFFF3EDDE, 0xFFA89E88, 0xFFFFFFFF, 0xFF9C927C, 0xFFF3EDDE}, null));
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
            p.setColor(0xFF26211B);
            c.drawCircle(cx, cy, r * .74f, p);
            p.setStrokeWidth(Math.max(1, r * .045f));
            p.setColor(0xFF4A4238);
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI / 14;
                c.drawLine(cx + (float) Math.cos(a) * r * .62f, cy + (float) Math.sin(a) * r * .62f, cx + (float) Math.cos(a) * r * .73f, cy + (float) Math.sin(a) * r * .73f, p);
            }
            p.setShader(new RadialGradient(cx - r * .25f, cy - r * .3f, r, 0xFF4A4238, 0xFF17130E, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * .6f, p);
            p.setShader(new RadialGradient(cx - r * .1f, cy - r * .12f, r * .4f, 0xFFF6E3AE, 0xFF8C7134, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * .24f, p);
            p.setShader(null);
            double a = Math.toRadians(135 + 270.0 * (value - min) / Math.max(1, max - min));
            p.setColor(0xFFFBF6E9);
            p.setStrokeWidth(r * .11f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx + (float) Math.cos(a) * r * .3f, cy + (float) Math.sin(a) * r * .3f, cx + (float) Math.cos(a) * r * .66f, cy + (float) Math.sin(a) * r * .66f, p);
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
                p.setColor(i >= lit ? 0xFF5A4E39 : i > 13 ? RED : i > 10 ? FLASH : GREEN);
                c.drawRect(w * .7f, y + 2, w * .84f, y + span / segments - 1, p);
            }
            p.setColor(0xFF8F846D);
            for (int i = 0; i <= 6; i++) c.drawRect(w * .16f, pad + span * i / 6, x - dp(this, 7), pad + span * i / 6 + 2, p);
            p.setColor(0xFF332B1E);
            c.drawRoundRect(new RectF(x - dp(this, 3), pad, x + dp(this, 3), pad + span), 4, 4, p);
            float y = pad + span * (1 - value / max);
            RectF cap = new RectF(x - dp(this, 14), y - dp(this, 12), x + dp(this, 14), y + dp(this, 12));
            p.setColor(0x55001B33);
            c.drawRoundRect(new RectF(cap.left, cap.top + 6, cap.right, cap.bottom + 6), 6, 6, p);
            p.setShader(new LinearGradient(0, cap.top, 0, cap.bottom, new int[]{0xFFFFFFFF, 0xFFB4AA92, 0xFFF4EEDF, 0xFF9A8F78}, null, Shader.TileMode.CLAMP));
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

        private static final int DARK = 0xFF2B1A05, BROWN = 0xFF5E3B0C, BRICK = 0xFF8E2A14, OLIVE = 0xFF2F4512, GHOST = 0x1C2B1A05;
        // Segments a b c d e f g
        private static final int[] DIGITS = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};

        private void digit(Canvas c, int mask, float x, float y, float w, float h, int color) {
            float t = w * .2f, m = h / 2;
            float[][] seg = {{t / 2, 0, w - t / 2, t}, {w - t, t / 2, w, m - 1}, {w - t, m + 1, w, h - t / 2}, {t / 2, h - t, w - t / 2, h},
                {0, m + 1, t, h - t / 2}, {0, t / 2, t, m - 1}, {t / 2, m - t / 2, w - t / 2, m + t / 2}};
            for (int i = 0; i < 7; i++) {
                p.setColor((mask >> i & 1) == 1 ? color : GHOST);
                c.drawRoundRect(new RectF(x + seg[i][0], y + seg[i][1], x + seg[i][2], y + seg[i][3]), t / 3, t / 3, p);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = dp(this, 14), span = w - 2 * x;
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFC9BB98);
            c.drawRoundRect(new RectF(0, 0, w, h), dp(this, 12), dp(this, 12), p);
            p.setColor(0xFF241C10);
            c.drawRoundRect(new RectF(dp(this, 4), dp(this, 4), w - dp(this, 4), h - dp(this, 4)), dp(this, 9), dp(this, 9), p);
            p.setShader(new RadialGradient(w / 2, h * .4f, Math.max(w, h) * .75f, 0xFFF0C46C, 0xFFC8862C, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(dp(this, 7), dp(this, 7), w - dp(this, 7), h - dp(this, 7)), dp(this, 7), dp(this, 7), p);
            p.setShader(null);
            text(c, p, info.name, x, h * .11f, h * .085f, span * .74f, DARK, Paint.Align.LEFT);
            text(c, p, info.signature, w - x, h * .11f, h * .085f, span * .22f, BRICK, Paint.Align.RIGHT);
            p.setColor(0x552B1A05);
            c.drawRect(x, h * .175f, w - x, h * .175f + 2, p);
            // Tempo sur trois chiffres
            float dh = h * .24f, dw = Math.min(dh * .52f, span * .1f);
            int bpm = info.bpm;
            for (int i = 0; i < 3; i++) {
                int unit = i == 0 ? 100 : i == 1 ? 10 : 1;
                digit(c, bpm >= unit ? DIGITS[bpm / unit % 10] : 0, x + i * dw * 1.3f, h * .215f, dw, dh, info.beat == 0 ? BRICK : DARK);
            }
            text(c, p, info.bpm == info.origin ? "BPM  origine" : "BPM  (orig. " + info.origin + ")", x, h * .505f, h * .058f, span * .38f, BROWN, Paint.Align.LEFT);
            float right = x + span * .43f, room = span * .57f;
            text(c, p, info.state, right, h * .27f, h * .12f, room, OLIVE, Paint.Align.LEFT);
            text(c, p, info.next, right, h * .39f, h * .08f, room, BRICK, Paint.Align.LEFT);
            text(c, p, info.bar, right, h * .505f, h * .065f, room, DARK, Paint.Align.LEFT);
            icon(c, p, DRUM, x + h * .035f, h * .595f, h * .065f, BROWN);
            text(c, p, info.kit, x + h * .095f, h * .595f, h * .062f, span * .5f, BROWN, Paint.Align.LEFT);
            text(c, p, info.extra, w - x, h * .595f, h * .058f, span * .4f, BROWN, Paint.Align.RIGHT);
            float cell = span / Style.COUNT;
            for (int i = 0; i < Style.COUNT; i++) {
                RectF r = new RectF(x + i * cell + 2, h * .655f, x + (i + 1) * cell - 2, h * .735f);
                p.setColor(i == info.current ? DARK : info.has[i] ? 0x382B1A05 : 0x102B1A05);
                c.drawRoundRect(r, 3, 3, p);
                text(c, p, MAP[i], r.centerX(), r.centerY(), h * .048f, cell - 4, i == info.current ? 0xFFF0C46C : info.has[i] ? DARK : 0x552B1A05, Paint.Align.CENTER);
            }
            float step = span / Kit.CHANNELS, seg = h * .022f;
            for (int i = 0; i < Kit.CHANNELS; i++) for (int s = 0; s < 6; s++) {
                p.setColor(info.levels[i] * 6 > s + .3f ? (s > 4 ? BRICK : DARK) : GHOST);
                float top = h * .885f - (s + 1) * seg;
                c.drawRect(x + i * step + 2, top + 2, x + (i + 1) * step - 2, top + seg, p);
            }
            float beat = span / Math.max(1, info.beats);
            for (int i = 0; i < info.beats; i++) {
                p.setColor(i == info.beat ? (i == 0 ? BRICK : DARK) : 0x2A2B1A05);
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
            p.setColor(0xFFD8CCAE);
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
                    p.setColor(0xFFBBAC8A);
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
            p.setColor(isPressed() ? 0xFFEADFC0 : current ? 0xFFEFE4C6 : WHITE);
            c.drawRect(0, 0, w, h, p);
            if (current) { p.setColor(SKY); c.drawRect(0, 0, dp(this, 4), h, p); }
            p.setColor(0xFFDCD1B6);
            c.drawRect(x, h - 2, w, h, p);
            if (listen) {
                p.setColor(playing ? GREEN : 0xFFEBE2CC);
                c.drawCircle(dp(this, 30), h / 2, dp(this, 17), p);
                icon(c, p, playing ? STOP : PLAY, dp(this, 30), h / 2, dp(this, 14), playing ? WHITE : DEEP);
            }
            float right = w - z * (star ? 2 : 1) - dp(this, 4), sideWidth = side.isEmpty() ? 0 : dp(this, 46), room = right - sideWidth - x;
            text(c, p, title, x, h * .36f, dp(this, 16), room, INK, Paint.Align.LEFT);
            text(c, p, detail, x, h * .69f, dp(this, 12), room, SOFT, Paint.Align.LEFT);
            if (!side.isEmpty()) text(c, p, side, right, h / 2, dp(this, 20), sideWidth, DEEP, Paint.Align.RIGHT);
            if (star) icon(c, p, STAR, w - z * 1.5f, h / 2, dp(this, 17), favorite ? FLASH : 0xFFCFC3A6);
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
            p.setColor(on ? SKY : 0xFFC3B799);
            c.drawRoundRect(new RectF(w - dp(this, 58), h / 2 - r, w - dp(this, 8), h / 2 + r), r, r, p);
            float x = on ? w - dp(this, 20) : w - dp(this, 46);
            p.setShader(new RadialGradient(x - r / 3, h / 2 - r / 3, r * 1.6f, 0xFFFFFFFF, 0xFFA89E88, Shader.TileMode.CLAMP));
            c.drawCircle(x, h / 2, r + dp(this, 2), p);
            p.setShader(null);
            p.setColor(0xFFDCD1B6);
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

    /** Vu-mètre à aiguille. */
    public static final class Vu extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float level;

        public Vu(Context c) { super(c); }

        public void level(float v) {
            // L'aiguille monte vite et retombe doucement.
            float n = v > level ? v : level * .88f + v * .12f;
            if (Math.abs(n - level) > .005f) { level = n; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h * .84f, r = Math.min(w * .5f, h * .66f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFF2C2822);
            c.drawRoundRect(new RectF(0, 0, w, h), dp(this, 6), dp(this, 6), p);
            p.setShader(new LinearGradient(0, 0, 0, h, 0xFFFAEFCB, 0xFFE4C987, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(dp(this, 3), dp(this, 3), w - dp(this, 3), h - dp(this, 3)), dp(this, 4), dp(this, 4), p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(this, 1));
            for (int i = 0; i <= 8; i++) {
                double a = Math.toRadians(220 + i * 12.5);
                p.setColor(i > 5 ? 0xFFB1503A : 0xFF2C2822);
                c.drawLine(cx + (float) Math.cos(a) * r * .84f, cy + (float) Math.sin(a) * r * .84f, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, p);
            }
            double a = Math.toRadians(220 + 100 * Math.min(1, level));
            p.setStrokeWidth(dp(this, 1.5f));
            p.setColor(0xFF1A1206);
            c.drawLine(cx, cy, cx + (float) Math.cos(a) * r * .95f, cy + (float) Math.sin(a) * r * .95f, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, dp(this, 4), p);
            text(c, p, "VU", cx, h * .66f, dp(this, 10), w, 0xFF5E3B0C, Paint.Align.CENTER);
        }
    }

    /** Étiquette en ruban adhésif, avec un voyant qui s'allume à chaque frappe. */
    public static final class Tape extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;
        private final int color;
        private boolean lit;

        public Tape(Context c, String name, int color) { super(c); this.name = name; this.color = color; setClickable(true); }

        public void lit(boolean on) { if (on != lit) { lit = on; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), top = h * .16f, bottom = h * .88f, t = dp(this, 3);
            Path tape = new Path();
            tape.moveTo(t, top);
            tape.lineTo(w - t, top - t / 2);
            for (int i = 1; i <= 6; i++) tape.lineTo(w - t + (i % 2 == 0 ? 0 : t), top + (bottom - top) * i / 6);
            tape.lineTo(t, bottom + t / 2);
            for (int i = 5; i >= 0; i--) tape.lineTo(t - (i % 2 == 0 ? 0 : t), top + (bottom - top) * i / 6);
            tape.close();
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFEFDFAE);
            c.drawPath(tape, p);
            p.setColor(color);
            c.drawRect(t * 2, bottom - dp(this, 7), w - t * 2, bottom - dp(this, 3), p);
            text(c, p, name, w / 2, h * .46f, dp(this, 13), w - dp(this, 10), 0xFF2C2822, Paint.Align.CENTER);
            p.setColor(lit ? 0xFFE2543A : 0x40524632);
            c.drawCircle(w - dp(this, 9), dp(this, 5), dp(this, 3.5f), p);
        }
    }

    /** Pad du studio : frapper en haut pour fort, en bas pour doux. */
    public static final class Pad extends View {
        public interface Listener { void onHit(int velocity); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;
        private final int color;
        private boolean erase;

        public Pad(Context c, String name, int color, Listener l) {
            super(c);
            this.name = name; this.color = color;
            setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    float y = Math.max(0, Math.min(1, e.getY() / Math.max(1, getHeight())));
                    setPressed(true);
                    invalidate();
                    l.onHit(Math.round(127 - y * 70));
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    setPressed(false);
                    invalidate();
                }
                return true;
            });
        }

        public void erase(boolean e) { erase = e; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = dp(this, 3), r = dp(this, 9);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFF4A4238);
            c.drawRoundRect(new RectF(m, m, w - m, h - m), r, r, p);
            RectF face = new RectF(m * 2, m * 2, w - m * 2, h - m * 2);
            p.setShader(new LinearGradient(0, face.top, 0, face.bottom, isPressed() ? 0xFFE9B85A : 0xFFF5EFE1, isPressed() ? 0xFFC8862C : 0xFFD8CCAE, Shader.TileMode.CLAMP));
            c.drawRoundRect(face, r - m, r - m, p);
            p.setShader(null);
            p.setColor(erase ? 0xFFB1503A : color);
            c.drawRect(face.left + dp(this, 10), face.bottom - dp(this, 9), face.right - dp(this, 10), face.bottom - dp(this, 4), p);
            text(c, p, name, w / 2, h / 2 - dp(this, 3), dp(this, 15), w - dp(this, 16), 0xFF2C2822, Paint.Align.CENTER);
        }
    }

    /** La boucle vue d'en haut : une ligne par instrument joué, avec la tête de lecture. */
    public static final class Roll extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Pattern pattern;
        private float head = -1;
        private String message = "";

        public Roll(Context c) { super(c); }

        public void show(Pattern now, float position, String text) {
            if (now != pattern || position != head || !text.equals(message)) { pattern = now; head = position; message = text; invalidate(); }
        }

        public void changed() { invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = dp(this, 6);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFF241C10);
            c.drawRoundRect(new RectF(0, 0, w, h), dp(this, 8), dp(this, 8), p);
            p.setColor(0xFFE6B25A);
            c.drawRoundRect(new RectF(3, 3, w - 3, h - 3), dp(this, 6), dp(this, 6), p);
            if (pattern == null) return;
            float span = w - 2 * m;
            for (int t = 0; t <= pattern.length; t += Pattern.PPQ) {
                p.setColor(t % pattern.barTicks == 0 ? 0x772B1A05 : 0x262B1A05);
                float x = m + span * t / pattern.length;
                c.drawRect(x, m, x + (t % pattern.barTicks == 0 ? 3 : 1), h - m, p);
            }
            java.util.List<Integer> rows = new java.util.ArrayList<>(pattern.notes());
            float row = (h - 2 * m) / Math.max(4, rows.size());
            p.setColor(0xFF2B1A05);
            for (int t = 0; t < pattern.length; t++) if (pattern.at(t) != null) for (int[] hit : pattern.at(t)) {
                int line = rows.indexOf(hit[2]);
                float x = m + span * t / pattern.length, y = h - m - (line + 1) * row, tall = row * (.35f + .5f * hit[1] / 127f);
                c.drawRect(x + 1, y + row - tall, x + Math.max(4, span / pattern.length * 14), y + row - 1, p);
            }
            if (head >= 0) { p.setColor(0xFF8E2A14); c.drawRect(m + span * head, 4, m + span * head + dp(this, 2), h - 4, p); }
            if (!message.isEmpty()) text(c, p, message, w / 2, h / 2, dp(this, 16), w - 2 * m, 0xFF2B1A05, Paint.Align.CENTER);
        }
    }

    /** Une étape d'arrangement ou de setlist. bars < 0 : pas de compteur de mesures. */
    public static final class Block {
        public final String title;
        public final int color;
        public int bars;
        public Block(String title, int color, int bars) { this.title = title; this.color = color; this.bars = bars; }
    }

    /** Liste de blocs que l'on déplace en les tirant par la poignée. */
    public static final class Arranger extends View {
        public interface Listener { void onMove(int from, int to); void onBars(int i, int delta); void onRemove(int i); void onTap(int i); }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Block> blocks;
        private final Listener listener;
        private int drag = -1, target;
        private float downX, downY, fingerY;

        public Arranger(Context c, List<Block> blocks, Listener l) { super(c); this.blocks = blocks; listener = l; setClickable(true); }

        private float rowH() { return dp(this, 56); }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(rowH() * blocks.size() + dp(this, 16))); }

        private int row(float y) { return Math.max(0, Math.min(blocks.size() - 1, (int) (y / rowH()))); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY(), w = getWidth();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = x; downY = y; drag = -1;
                    if (!blocks.isEmpty() && x < dp(this, 52) && y < rowH() * blocks.size()) {
                        drag = target = row(y);
                        fingerY = y;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (drag >= 0) {
                        fingerY = y;
                        target = row(y);
                        // Fait défiler quand on approche d'un bord.
                        android.graphics.Rect seen = new android.graphics.Rect();
                        View parent = (View) getParent().getParent();
                        if (getLocalVisibleRect(seen) && parent instanceof android.widget.ScrollView) {
                            if (y > seen.bottom - dp(this, 36)) parent.scrollBy(0, (int) dp(this, 9));
                            else if (y < seen.top + dp(this, 36)) parent.scrollBy(0, (int) -dp(this, 9));
                        }
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (drag >= 0) {
                        int from = drag;
                        drag = -1;
                        invalidate();
                        if (from != target) listener.onMove(from, target);
                    } else if (Math.abs(x - downX) < dp(this, 12) && Math.abs(y - downY) < dp(this, 12) && y < rowH() * blocks.size()) {
                        int i = row(y);
                        float end = w - dp(this, 40);
                        if (x > end) listener.onRemove(i);
                        else if (blocks.get(i).bars >= 0 && x > end - dp(this, 112)) listener.onBars(i, x > end - dp(this, 56) ? 1 : -1);
                        else listener.onTap(i);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    drag = -1;
                    invalidate();
                    return true;
                default: return true;
            }
        }

        @Override protected void onDraw(Canvas c) {
            float rowH = rowH();
            for (int shown = 0, i = 0; i < blocks.size(); i++) {
                if (i == drag) continue;
                if (drag >= 0 && shown == target) shown++;
                draw(c, blocks.get(i), shown * rowH, false);
                shown++;
            }
            if (drag >= 0) draw(c, blocks.get(drag), fingerY - rowH / 2, true);
        }

        private void draw(Canvas c, Block b, float y, boolean lifted) {
            float w = getWidth(), h = rowH(), m = dp(this, 4), end = w - dp(this, 40), mid = y + h / 2;
            RectF card = new RectF(m * 2, y + m, w - m * 2, y + h - m);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(lifted ? 0x662B1A05 : 0x222B1A05);
            c.drawRoundRect(new RectF(card.left, card.top + (lifted ? m * 2 : 3), card.right, card.bottom + (lifted ? m * 2 : 3)), m * 2, m * 2, p);
            p.setColor(lifted ? 0xFFF6E7BC : 0xFFF5EFE1);
            c.drawRoundRect(card, m * 2, m * 2, p);
            p.setColor(b.color);
            c.drawRect(dp(this, 42), card.top, dp(this, 49), card.bottom, p);
            p.setColor(0xFF8F846D);
            for (int i = -1; i <= 1; i++) for (int j = 0; j < 2; j++) c.drawCircle(dp(this, 21) + j * dp(this, 8), mid + i * dp(this, 7), dp(this, 2), p);
            text(c, p, b.title, dp(this, 58), mid, dp(this, 16), (b.bars >= 0 ? end - dp(this, 116) : end) - dp(this, 62), 0xFF2C2822, Paint.Align.LEFT);
            if (b.bars >= 0) {
                text(c, p, "−", end - dp(this, 92), mid, dp(this, 24), 0, 0xFF2E5660, Paint.Align.CENTER);
                text(c, p, "" + b.bars, end - dp(this, 56), mid, dp(this, 18), 0, 0xFF2C2822, Paint.Align.CENTER);
                text(c, p, "+", end - dp(this, 20), mid, dp(this, 22), 0, 0xFF2E5660, Paint.Align.CENTER);
            }
            text(c, p, "×", w - dp(this, 24), mid, dp(this, 20), 0, 0xFFB1503A, Paint.Align.CENTER);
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
            p.setColor(0xFFCCC0A2);
            c.drawRoundRect(new RectF(0, dp(this, 3), w, h - dp(this, 3)), r, r, p);
            for (int i = 0; i < names.length; i++) {
                float x = dp(this, 3) + i * cell;
                if (i == selected) {
                    RectF cap = new RectF(x, dp(this, 6), x + cell, h - dp(this, 6));
                    p.setShader(new LinearGradient(0, cap.top, 0, cap.bottom, 0xFFFFFFFF, 0xFFDED3B8, Shader.TileMode.CLAMP));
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
            if (isPressed()) { p.setColor(0x334F7D86); c.drawRect(0, 0, w, h, p); }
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
            p.setColor(dark ? 0xFF3D3527 : 0xFFA89A79);
            c.drawRoundRect(r, 10 * d, 10 * d, p);
            r.inset(2 * d, 2 * d);
            p.setShader(new LinearGradient(r.left, 0, r.right, 0, dark ? new int[]{0xFFDFD5BC, 0xFFF5EFE1, 0xFFD9CEB2} : new int[]{0xFFF1EADA, 0xFFFFFFFF, 0xFFE9E0CB}, null, Shader.TileMode.CLAMP));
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
                p.setColor(0xFFDCD1B6);
                c.drawRect(0, y + rowH - 1, getWidth(), y + rowH, p);
                text(c, p, names.get(r), dp(this, 4), y + rowH / 2, dp(this, 12), x0 - dp(this, 8), INK, Paint.Align.LEFT);
                for (int s = 0; s < 16; s++) {
                    int v = source.velocity(r, s);
                    p.setColor(v == 0 ? (s / 4 % 2 == 0 ? 0xFFE6DCC4 : 0xFFD5C9AC) : v < 65 ? 0xFFA9C2BE : v < 105 ? SKY : DEEP);
                    c.drawRoundRect(new RectF(x0 + s * cell + gap, y + gap * 3, x0 + (s + 1) * cell - gap, y + rowH - gap * 3), 4, 4, p);
                }
            }
        }
    }
}

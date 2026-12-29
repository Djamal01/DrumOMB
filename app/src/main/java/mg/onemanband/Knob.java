package mg.onemanband;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Potentiomètre : glisser vers le haut ou le bas. */
public final class Knob extends View {
    public interface Listener { void onValue(int v); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int min, max;
    private final Listener listener;
    private int value, startValue;
    private float startY;

    public Knob(Context c, int min, int max, int value, Listener listener) {
        super(c);
        this.min = min; this.max = max; this.listener = listener;
        set(value);
    }

    public void set(int v) {
        int next = Math.max(min, Math.min(max, v));
        if (next != value) { value = next; invalidate(); }
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) * .9f;
        paint.setColor(0xFF0C0D0E);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setColor(0xFF2E3136);
        canvas.drawCircle(cx, cy, r * .82f, paint);
        double angle = Math.toRadians(135 + 270.0 * (value - min) / Math.max(1, max - min));
        paint.setColor(0xFFF4E7C8);
        paint.setStrokeWidth(r * .12f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(cx + (float) Math.cos(angle) * r * .3f, cy + (float) Math.sin(angle) * r * .3f,
            cx + (float) Math.cos(angle) * r * .72f, cy + (float) Math.sin(angle) * r * .72f, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            startY = e.getY();
            startValue = value;
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            int before = value;
            set(startValue + Math.round((startY - e.getY()) / Math.max(1, getHeight()) * (max - min) / 2f));
            if (value != before) listener.onValue(value);
        }
        return true;
    }
}

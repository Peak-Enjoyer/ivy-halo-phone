package com.ivy.halo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.IntConsumer;

/** The color wheel: around it the color, towards the middle white. */
final class Wheel extends View {
    private final Paint hue = new Paint(Paint.ANTI_ALIAS_FLAG), white = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private final IntConsumer picked;
    private float cx, cy, r;
    private int rgb;

    Wheel(Context c, IntConsumer picked) {
        super(c);
        this.picked = picked;
        setContentDescription("Color wheel");
    }

    void show(int rgb) {
        this.rgb = rgb;
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        int side = Math.min(MeasureSpec.getSize(w), MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(h));
        setMeasuredDimension(side, side);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        cx = w / 2f;
        cy = h / 2f;
        r = Math.max(1, Math.min(cx, cy) - 16 * dp);
        hue.setShader(new SweepGradient(cx, cy, new int[] {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000}, null));
        white.setShader(new RadialGradient(cx, cy, r, 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        c.drawCircle(cx, cy, r, hue);
        c.drawCircle(cx, cy, r, white);
        float[] p = Light.place(rgb);
        double a = Math.toRadians(p[0]);
        float x = cx + (float) Math.cos(a) * p[1] * r, y = cy + (float) Math.sin(a) * p[1] * r;
        dot.setColor(0xFF141517);
        c.drawCircle(x, y, 16 * dp, dot);
        dot.setColor(Color.WHITE);
        c.drawCircle(x, y, 14 * dp, dot);
        dot.setColor(0xFF000000 | rgb);
        c.drawCircle(x, y, 11 * dp, dot);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        float dx = e.getX() - cx, dy = e.getY() - cy, far = (float) Math.hypot(dx, dy);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (far > r + 16 * dp) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (e.getActionMasked() != MotionEvent.ACTION_MOVE) {
            return true;
        }
        rgb = Light.wheel((float) Math.toDegrees(Math.atan2(dy, dx)), Math.min(1, far / r));
        invalidate();
        picked.accept(rgb);
        return true;
    }
}

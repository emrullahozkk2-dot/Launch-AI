package com.emo.launchai;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Cudi'nin göz ikonu. Duruma göre renk ve hareket değiştirir. */
public class EyeView extends View {
    private int state = 0;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF eye = new RectF();
    private final RectF bg = new RectF();
    private final Path clip = new Path();

    public EyeView(Context c) {
        super(c);
    }

    public void setState(int s) {
        state = s;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int d = (int) (getResources().getDisplayMetrics().density * 84);
        setMeasuredDimension(d, d * 2 / 3);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        long t = SystemClock.uptimeMillis();

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xCC101820);
        bg.set(0, 0, w, h);
        c.drawRoundRect(bg, h / 2f, h / 2f, p);

        float cx = w / 2f;
        float cy = h / 2f;
        float open = 1f;
        long bt = t % 4000;
        if (bt < 160) open = Math.max(0.08f, Math.abs(bt - 80) / 80f);

        float eh = h * 0.30f * open;
        eye.set(w * 0.12f, cy - eh, w * 0.88f, cy + eh);
        p.setColor(0xFFEFF3F6);
        c.drawOval(eye, p);

        int col;
        switch (state) {
            case 1: col = 0xFF2ECC71; break;
            case 2: col = 0xFFF39C12; break;
            case 3: col = 0xFF3498DB; break;
            case 4: col = 0xFFE74C3C; break;
            case 5: col = 0xFF9B59B6; break;
            default: col = 0xFF5D6D7E; break;
        }

        float dx = 0f;
        float r = h * 0.26f;
        if (state == 2) dx = (float) Math.sin(t / 180.0) * w * 0.18f;
        else if (state == 0) dx = (float) Math.sin(t / 1500.0) * w * 0.05f;
        else if (state == 5) dx = (float) Math.sin(t / 300.0) * w * 0.10f;
        if (state == 1) r *= 1f + 0.12f * (float) Math.sin(t / 120.0);
        if (state == 3) r *= 1f + 0.10f * (float) Math.sin(t / 90.0);

        clip.reset();
        clip.addOval(eye, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        p.setColor(col);
        c.drawCircle(cx + dx, cy, r, p);
        p.setColor(0xFF0B0F14);
        c.drawCircle(cx + dx, cy, r * 0.45f, p);
        p.setColor(0xCCFFFFFF);
        c.drawCircle(cx + dx - r * 0.25f, cy - r * 0.30f, r * 0.14f, p);
        c.restore();

        postInvalidateDelayed(33);
    }
}

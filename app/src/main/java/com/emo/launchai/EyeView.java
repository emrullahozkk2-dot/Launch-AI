package com.emo.launchai;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Miniature signal processor: voice waves, orbiting packets and typing indicators. */
public class EyeView extends View {
    private int state;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path wave = new Path();

    public EyeView(Context c) {
        super(c);
        setContentDescription("Cudi sesli asistan");
        setClickable(true);
    }

    public void setState(int s) {
        state = s;
        String[] desc = {"beklemede", "dinliyor", "işliyor", "konuşuyor", "hata", "yükleniyor"};
        setContentDescription("Cudi " + desc[Math.max(0, Math.min(5, s))]);
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        setMeasuredDimension(Math.round(d * 96), Math.round(d * 62));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float scale = Math.min(w / 96f, h / 62f);
        c.save();
        c.scale(scale, scale);
        double t = SystemClock.uptimeMillis() / 1000.0;
        int accent;
        switch (state) {
            case Reader.LISTEN: accent = 0xff38fbd3; break;
            case Reader.THINK: accent = 0xffb49aff; break;
            case Reader.SPEAK: accent = 0xff56ceff; break;
            case Reader.ERR: accent = 0xffff717d; break;
            case Reader.LOAD: accent = 0xffffc968; break;
            default: accent = 0xff688aab; break;
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 96, 62, 0xf5152235, 0xf508111e, Shader.TileMode.CLAMP));
        rect.set(1,1,95,61);
        c.drawRoundRect(rect, 19,19,p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f);
        p.setColor(0x7067a4db);
        c.drawRoundRect(rect,19,19,p);
        p.setStyle(Paint.Style.FILL);

        // A small live signal LED and data packet traces.
        p.setColor(accent);
        c.drawCircle(11,11,2.4f,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
        p.setColor((accent&0xffffff)|0x55000000);
        for(int i=0;i<3;i++){float r=14+i*6;rect.set(48-r,31-r,48+r,31+r);c.drawArc(rect,(float)(t*(i%2==0?55:-40)+i*95),110,false,p);}
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x705db3eb);
        c.drawRoundRect(79,10,87,12,1,1,p);
        c.drawRoundRect(83,14,87,16,1,1,p);
        p.setStrokeCap(Paint.Cap.ROUND);

        // The middle is an animated waveform rather than a static eye.
        float amplitude = state == Reader.LISTEN ? 12f : state == Reader.SPEAK ? 15f :
            state == Reader.THINK || state == Reader.LOAD ? 8f : 3.5f;
        wave.reset();
        for (int x = 9; x <= 87; x++) {
            double envelope = Math.sin(Math.PI * (x-9)/78.0);
            float y = 31 + (float)(Math.sin(x*.27 - t*6) * Math.sin(x*.092 + t*2.7) * envelope * amplitude);
            if (x==9) wave.moveTo(x,y); else wave.lineTo(x,y);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5);
        p.setColor((accent & 0x00ffffff) | 0x25000000);
        c.drawPath(wave,p);
        p.setStrokeWidth(1.8f);
        p.setColor(accent);
        c.drawPath(wave,p);
        p.setStyle(Paint.Style.FILL);

        // Typing/data pulses: no fake diagnostic text or actual code.
        for(int i=0;i<5;i++){
            float x=17+i*13;
            int alpha=(state==Reader.IDLE ? 70 : (int)(95+150*(0.5+0.5*Math.sin(t*5-i*1.1))));
            p.setColor((accent & 0x00ffffff)|(alpha<<24));
            c.drawRoundRect(x,47,x+7+((i%2)*3),49,1,1,p);
        }
        p.setColor(0x889ebbd8);
        p.setTextSize(8);
        p.setTypeface(android.graphics.Typeface.MONOSPACE);
        c.drawText("AI", 10, 58,p);
        String mark= state==Reader.THINK ? "{...}" : state==Reader.LISTEN ? "RX" : state==Reader.SPEAK ? "TX" : state==Reader.ERR ? "!" : ">";
        p.setColor(accent);
        c.drawText(mark, 66, 58,p);
        c.restore();
        postInvalidateDelayed(state==Reader.IDLE ? 180 : 40);
    }
}


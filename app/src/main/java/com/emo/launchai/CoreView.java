package com.emo.launchai;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Animated original optical core, rendered at native device resolution. */
final class CoreView extends View {
    private final Paint p=new Paint(3);
    private final Path path=new Path();
    private final RectF rect=new RectF();
    private int state=Reader.IDLE;
    CoreView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);setClickable(true);setFocusable(true);}
    void state(int s){state=s;setContentDescription("Cudi: "+label(s)+". Dokunarak uyandır veya sözünü kes.");invalidate();}
    static String label(int s){switch(s){case Reader.LISTEN:return "Dinliyorum";case Reader.SPEAK:return "Konuşuyorum";case Reader.THINK:return "Düşünüyorum";case Reader.LOAD:return "Hazırlanıyorum";case Reader.ERR:return "Bağlantıyı kontrol et";default:return "Hey Asistan";}}
    private void color(int c,int alpha){p.setColor((c&0xffffff)|(alpha<<24));}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),cx=w/2,cy=h*.47f,R=Math.min(w*.38f,h*.34f);
        if(R<=0)return;
        float t=SystemClock.uptimeMillis()/1000f;
        int accent=state==Reader.SPEAK?0xff60a5ff:state==Reader.LISTEN?0xff37f5d3:state==Reader.THINK?0xffb899ff:state==Reader.ERR?0xffff7589:0xff528fae;
        p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(cx,cy,R*1.65f,new int[]{0xff142e46,0xff081725,0xff030a11},null,Shader.TileMode.CLAMP));c.drawPaint(p);p.setShader(null);
        c.save();c.translate(cx,cy);
        // Perspective rings. Wavefronts travel toward the iris when listening, outward when speaking.
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<6;i++){
            float phase=(t*.65f+i/6f)%1f;if(state==Reader.LISTEN)phase=1-phase;
            float radius=R*(.58f+.65f*phase);
            float strength=state==Reader.SPEAK?1:state==Reader.LISTEN?Math.min(1,VoiceService.micLevel*3):0;
            int alpha=(int)(18+strength*120*Math.sin(Math.PI*phase));
            p.setStrokeWidth(1+R*.009f*(1-phase));color(accent,alpha);
            rect.set(-radius,-radius*.64f,radius,radius*.64f);c.save();c.rotate(-15+i*6);c.drawOval(rect,p);c.restore();
        }
        // Layered lens with spherical lighting, orbit paths, and an illuminated pupil.
        p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(-R*.17f,-R*.20f,R*.79f,new int[]{0xff2a4867,0xff0f233b,0xff050d19},new float[]{0,.48f,1},Shader.TileMode.CLAMP));c.drawCircle(0,0,R*.69f,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(R*.011f);color(accent,110);c.drawCircle(0,0,R*.69f,p);
        for(int j=0;j<68;j++){
            double a=2*Math.PI*j/68+t*.08;
            float inner=R*(.35f+.035f*(float)Math.sin(j*2.7+t*2)),outer=R*.62f;
            p.setStrokeWidth(j%5==0?R*.012f:R*.005f);color(accent,j%5==0?190:65);
            c.drawLine((float)Math.cos(a)*inner,(float)Math.sin(a)*inner,(float)Math.cos(a+.12)*outer,(float)Math.sin(a+.12)*outer,p);
        }
        for(int i=0;i<3;i++){float r=R*(.46f+i*.095f);rect.set(-r,-r,r,r);p.setStrokeWidth(R*.012f);color(accent,120);c.drawArc(rect,t*(i%2==0?24:-32)+i*95,95,false,p);}
        p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(-R*.09f,-R*.08f,R*.43f,new int[]{0xff162a43,0xff081725,0xff02070e},null,Shader.TileMode.CLAMP));c.drawCircle(0,0,R*.33f,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(R*.012f);color(accent,230);c.drawCircle(0,0,R*.33f,p);
        // Three-dimensional signal trace across the pupil.
        path.reset();float amp=state==Reader.SPEAK?R*.12f:state==Reader.LISTEN?R*(.025f+.12f*Math.min(1,VoiceService.micLevel*3)):R*.035f;
        for(int i=0;i<=100;i++){float x=(i/100f-.5f)*R*.58f;float y=(float)(Math.sin(i*.22+(state==Reader.LISTEN?1:-1)*t*8)*Math.sin(Math.PI*i/100)*amp);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
        p.setStrokeWidth(R*.035f);color(accent,35);c.drawPath(path,p);p.setStrokeWidth(R*.011f);color(accent,255);c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(-R*.42f,-R*.52f,R*.29f,-R*.22f,0x88ffffff,0x00ffffff,Shader.TileMode.CLAMP));rect.set(-R*.43f,-R*.55f,R*.28f,-R*.35f);c.drawOval(rect,p);p.setShader(null);
        c.restore();
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(Math.max(14,getResources().getDisplayMetrics().scaledDensity*18));p.setColor(0xffc7dcea);c.drawText(label(state),cx,Math.min(h*.89f,cy+R*1.29f),p);
        if(isShown())postInvalidateDelayed(state==Reader.IDLE?100:33);
    }
}

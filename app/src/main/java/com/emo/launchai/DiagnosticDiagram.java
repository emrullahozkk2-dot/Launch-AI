package com.emo.launchai;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Educational component-flow schematic; not a vehicle-specific location drawing. */
final class DiagnosticDiagram extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private String type="Genel";
    DiagnosticDiagram(Context c){super(c);setContentDescription("Genel tanı şeması. Araç üzerindeki kesin konum değildir.");}
    void setFamily(String t){type=t;invalidate();}
    private void label(Canvas c,String s,float x,float y,float size,int color){
        p.setColor(color);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);
    }
    private void box(Canvas c,String s,float x,float y,float w,float h,float scale){
        p.setColor(Color.rgb(27,52,65));c.drawRoundRect(x,y,x+w,y+h,9*scale,9*scale,p);
        p.setColor(Color.rgb(60,209,196));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f*scale);c.drawRoundRect(x,y,x+w,y+h,9*scale,9*scale,p);p.setStyle(Paint.Style.FILL);
        label(c,s,x+w/2,y+h/2+4*scale,12*scale,Color.WHITE);
    }
    private void arrow(Canvas c,float x,float y,float end,float scale){
        p.setColor(Color.rgb(93,219,207));p.setStrokeWidth(2*scale);c.drawLine(x,y,end,y,p);c.drawLine(end,y,end-7*scale,y-5*scale,p);c.drawLine(end,y,end-7*scale,y+5*scale,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float scale=Math.min(getWidth()/360f,getHeight()/130f);if(scale<=0)return;c.drawColor(Color.rgb(15,27,36));c.save();c.translate((getWidth()-360*scale)/2,0);
        String[] parts;String detail;
        switch(type){
            case "EGR":parts=new String[]{"Egzoz","EGR valfi","Emme"};detail="Valf • soket/kablo • gaz kanalları";break;
            case "DPF":parts=new String[]{"Egzoz","DPF","Çıkış"};detail="Basınç hortumları • sensör • filtre";break;
            case "Turbo":parts=new String[]{"Hava","Turbo","Emme"};detail="Basınç sensörü • vakum/aktüatör • hortum";break;
            case "Enjektör":parts=new String[]{"Yakıt","Rail","Enjektör"};detail="Besleme • soket • geri dönüş";break;
            case "ABS":parts=new String[]{"Tekerlek","Sensör","ABS ECU"};detail="Sensör • kablo • enkoder";break;
            default:parts=new String[]{"Besleme","Bileşen","ECU"};detail="Besleme • sinyal • bağlantı";break;
        }
        label(c,type+" — genel sistem şeması",180*scale,21*scale,13*scale,Color.WHITE);
        float y=35*scale,w=94*scale,h=42*scale;
        for(int i=0;i<3;i++){float x=(10+i*122)*scale;box(c,parts[i],x,y,w,h,scale);if(i<2)arrow(c,x+w+3*scale,y+h/2,x+w+23*scale,scale);}
        label(c,detail,180*scale,98*scale,11*scale,Color.rgb(180,210,215));
        label(c,"Temsili; araçtaki kesin yer için marka/model/motor gerekir.",180*scale,117*scale,10*scale,Color.LTGRAY);c.restore();
    }
}

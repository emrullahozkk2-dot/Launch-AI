package com.emo.launchai;
public class VoiceGateTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        VoiceGate v=new VoiceGate();short[] quiet=new short[640],loud=new short[640];java.util.Arrays.fill(quiet,(short)80);java.util.Arrays.fill(loud,(short)1200);
        check(!v.allow(quiet,640,true));check(v.allow(loud,640,true));check(v.allow(quiet,640,true));
        for(int i=0;i<15;i++)v.allow(quiet,640,true);
        check(!v.allow(quiet,640,true));check(v.allow(quiet,640,false));
        check(VoiceCommands.localAction("Launch aç").equals("open_launch"));check(VoiceCommands.localAction("yerel tanılamaya gir").equals("local_diagnosis"));
        check(VoiceCommands.localAction("geri dön").equals("back"));check(VoiceCommands.explicitNavigation("motor menüsüne gir"));check(!VoiceCommands.explicitNavigation("EGR nasıl açılır"));
        System.out.println("PASS: near voice gate, hold, local command priority");
    }
}

package com.emo.launchai;
public class CommandRouterTest {
  static void eq(String got,String want){if(!got.equals(want))throw new AssertionError(got+" != "+want);}
  public static void main(String[] args){
    eq(VoiceCommands.localAction("ana ekrana geç"),"home");eq(VoiceCommands.localAction("ana ekrana dön"),"home");
    eq(VoiceCommands.localAction("ana sayfaya geç"),"home");eq(VoiceCommands.localAction("geri geç"),"back");
    eq(VoiceCommands.localAction("Chrome aç"),"open_app");eq(VoiceCommands.appTarget("YouTube uygulamasını aç"),"youtube");
    eq(VoiceCommands.localAction("Launch aç"),"open_launch");eq(VoiceCommands.localAction("yerel tanılamaya gir"),"local_diagnosis");
    eq(VoiceCommands.localAction("canlı verileri oku ve yorumla"),"live_data");eq(VoiceCommands.localAction("ekranda ne var"),"read_screen");
    eq(VoiceCommands.localAction("hata kodlarını oku"),"read_faults");eq(VoiceCommands.localAction("Bugün nasılsın"),"");
    eq(VoiceCommands.appTarget("hata kodlarını sil"),"");
    byte[] b=new byte[480];new RobotPcm().apply(b);for(byte v:b)if(v!=0)throw new AssertionError("silence");
    System.out.println("PASS: home, app, read-screen, live-data, diagnostic and general chat routes");
  }
}

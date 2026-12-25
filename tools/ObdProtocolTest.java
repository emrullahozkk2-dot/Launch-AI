package com.emo.launchai;
public class ObdProtocolTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void eq(String got,String expected){if(!got.equals(expected))throw new AssertionError(got+" != "+expected);}
    static void clearCase(String[] replies,String expected,boolean fail)throws Exception{
        StringBuilder commands=new StringBuilder();int[] index={0};boolean failed=false;
        try{ObdProtocol.clear((command,timeout)->{commands.append(command).append(' ');return replies[index[0]++];});}catch(java.io.IOException e){failed=true;}
        eq(commands.toString().trim(),expected);check(failed==fail);
    }
    public static void main(String[] args)throws Exception{
        clearCase(new String[]{"NO DATA"},"010D",true);
        clearCase(new String[]{"410D01"},"010D",true);
        clearCase(new String[]{"410D00","410C1AF8"},"010D 010C",true);
        clearCase(new String[]{"410D00","NO DATA"},"010D 010C",true);
        clearCase(new String[]{"410D00","410C0000","NO DATA"},"010D 010C 04",true);
        clearCase(new String[]{"410D00","410C0000","44"},"010D 010C 04",false);
        eq(ObdProtocol.codes("03\r43 01 71 03 00 00 00\r>",0x43).toString(),"[P0171, P0300]");
        eq(ObdProtocol.codes("43 40 01 80 10 C1 23\r430000",0x43).toString(),"[C0001, B0010, U0123]");
        eq(ObdProtocol.codes("NO DATA\rCAN ERROR\r>",0x43).toString(),"[]");
        check(ObdProtocol.frames("NO DATA",0x43,-1).isEmpty());
        check(!ObdProtocol.frames("430000",0x43,-1).isEmpty());
        check(ObdProtocol.stopped("410D00"));check(!ObdProtocol.stopped("NO DATA"));check(!ObdProtocol.stopped("410D01"));
        check(!ObdProtocol.stopped("410D00\r410D02"));
        check(ObdProtocol.engineOff("410C0000"));check(!ObdProtocol.engineOff("410C0001"));check(!ObdProtocol.engineOff("410C00"));
        eq(ObdProtocol.value("010C","410C1AF8"),"Motor devri: 1726,0 dev/dk");
        eq(ObdProtocol.value("0105","41057B"),"Soğutma suyu: 83,0 °C");
        eq(ObdProtocol.value("0106","410680"),"Kısa dönem yakıt düzeltmesi B1: 0,0 %");
        eq(ObdProtocol.value("0142","414230D4"),"Kontrol modülü voltajı: 12,5 V");
        eq(ObdProtocol.value("010C","410C1A"),"");
        eq(ObdProtocol.value("0105","410D00"),"");
        eq(VoiceCommands.localAction("Aracı tara"),"obd_scan");
        eq(VoiceCommands.localAction("hata kodlarını sil"),"obd_clear");
        eq(VoiceCommands.localAction("hataları sil"),"obd_clear");
        eq(VoiceCommands.localAction("canlı veri değer kontrolü yap"),"live_data");
        eq(VoiceCommands.localAction("canlı değerleri kontrol et"),"live_data");
        eq(VoiceCommands.localAction("bugünün haberlerini oku"),"web_research");
        eq(VoiceCommands.localAction("P0171 için internetten araştırma yap"),"web_research");
        eq(VoiceCommands.localAction("haberler uygulamasını aç"),"open_app");
        System.out.println("PASS: OBD codes, units, malformed responses, clear preconditions and Turkish agent commands");
    }
}

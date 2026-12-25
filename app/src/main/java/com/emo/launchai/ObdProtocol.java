package com.emo.launchai;

import java.util.*;

/** Generic SAE J1979 engine OBD only. No manufacturer-specific or actuator commands. */
final class ObdProtocol {
    interface Exchange { String command(String command,int timeout)throws Exception; }
    static void clear(Exchange exchange)throws Exception{
        if(!stopped(exchange.command("010D",8000))||!engineOff(exchange.command("010C",8000)))throw new java.io.IOException("Silme için kontak açık, motor kapalı ve araç duruyor olmalı; hız ve devir sıfır olarak okunmalı.");
        if(frames(exchange.command("04",10000),0x44,-1).isEmpty())throw new java.io.IOException("Silme onayı ECU'dan gelmedi. Sonucu doğrulamak için yeniden tara; işlemi otomatik tekrarlamıyorum.");
    }
    static final String[] PIDS={"010C","010D","0105","0104","010B","010F","0110","0111","0106","0107","0142"};
    static List<byte[]> frames(String raw,int service,int pid){
        List<byte[]> out=new ArrayList<>();
        for(String line:raw.toUpperCase(Locale.ROOT).split("[\\r\\n>]+")){
            // Headers are disabled during initialization. Reject text, echo, CAN errors and odd bytes.
            String s=line.replaceAll("\\s+","");
            if(!s.matches("(?:[0-9A-F]{2})+")||s.length()<2)continue;
            byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
            if((b[0]&255)==service&&(pid<0||(b.length>1&&(b[1]&255)==pid)))out.add(b);
        }
        return out;
    }
    static List<String> codes(String raw,int service){
        LinkedHashSet<String> codes=new LinkedHashSet<>();
        for(byte[] b:frames(raw,service,-1))for(int i=1;i+1<b.length;i+=2){
            int a=b[i]&255,c=b[i+1]&255;if(a==0&&c==0)continue;
            codes.add("PCBU".charAt(a>>6)+String.format(Locale.ROOT,"%01X%01X%02X",(a>>4)&3,a&15,c));
        }
        return new ArrayList<>(codes);
    }
    static String value(String command,String raw){
        int pid=Integer.parseInt(command.substring(2),16);
        List<byte[]> list=frames(raw,0x41,pid);if(list.isEmpty())return "";
        byte[] b=list.get(0);if(b.length<3)return "";
        int a=b[2]&255,second=b.length>3?b[3]&255:0;
        if((pid==12||pid==16||pid==66)&&b.length<4)return "";
        switch(pid){
            case 12:return fmt("Motor devri",(a*256+second)/4.0,"dev/dk");
            case 13:return fmt("Araç hızı",a,"km/saat");
            case 5:return fmt("Soğutma suyu",a-40,"°C");
            case 4:return fmt("Hesaplanan motor yükü",a*100.0/255,"%");
            case 11:return fmt("Emme manifoldu mutlak basıncı",a,"kPa");
            case 15:return fmt("Emme havası",a-40,"°C");
            case 16:return fmt("Hava kütlesi",(a*256+second)/100.0,"g/s");
            case 17:return fmt("Gaz kelebeği konumu",a*100.0/255,"%");
            case 6:return fmt("Kısa dönem yakıt düzeltmesi B1",(a-128)*100.0/128,"%");
            case 7:return fmt("Uzun dönem yakıt düzeltmesi B1",(a-128)*100.0/128,"%");
            case 66:return fmt("Kontrol modülü voltajı",(a*256+second)/1000.0,"V");
            default:return "";
        }
    }
    private static String fmt(String label,double value,String unit){return label+": "+String.format(new Locale("tr","TR"),"%.1f",value)+" "+unit;}
    static boolean stopped(String raw){
        List<byte[]> list=frames(raw,0x41,13);
        return !list.isEmpty()&&list.stream().allMatch(b->b.length>=3&&b[2]==0);
    }
    static boolean engineOff(String raw){
        List<byte[]> list=frames(raw,0x41,12);
        return !list.isEmpty()&&list.stream().allMatch(b->b.length>=4&&b[2]==0&&b[3]==0);
    }
}

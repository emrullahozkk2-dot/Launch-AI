package com.emo.launchai;
public class OfflineHelpTest {
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);}
    public static void main(String[] args){
        check(OfflineHelp.chat("P0401 ne demek").contains("EGR akışı yetersiz"),"known code");
        check(OfflineHelp.fault("U0123","","Genel").contains("kesin tanımı yerel kaynakta yok"),"unknown code");
        check(OfflineHelp.chat("merhaba").contains("Çevrimdışı"),"greeting");
        check(OfflineHelp.chat("rastgele bir soru").contains("güvenilir bir yanıt"),"unknown question");
        check(OfflineHelp.live("RPM 850").contains("RPM 850"),"read original measurement");
        check(OfflineHelp.live("RPM 850").contains("karar veremem"),"no invented thresholds");
        System.out.println("PASS: offline fault, conversation and live-data fallbacks");
    }
}

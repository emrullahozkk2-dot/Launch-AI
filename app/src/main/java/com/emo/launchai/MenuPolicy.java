package com.emo.launchai;
import java.util.Locale;
/** Exact, read-only menu aliases. Never dispatch writes, actuator tests or security functions. */
final class MenuPolicy {
    static boolean blocked(String text){
        String t=VoiceCommands.fold(text);
        // Keep read-only "hata kodları" distinct from writing/coding/clearing codes.
        return t.matches(".*\\b(sil(?:me[a-z]*|mek|in|iniz|di[a-z]*)?|delete|erase|clear|reset|sifirla[a-z]*|program[a-z]*|kodla(?:ma[a-z]*|mak|yin|yiniz|di[a-z]*)?|coding|flash[a-z]*|write|yaz[a-z]*|adapt[a-z]*|immo[a-z]*|update|guncelle[a-z]*|format|kalibr[a-z]*|calibr[a-z]*|regener[a-z]*|rejener[a-z]*|actuat[a-z]*|aktivasyon|aktivieren|aktif test|active test|output test|aksiyon testi|anahtar programlama|emisyon iptali)\\b.*");
    }
    static String safeFamily(String raw){
        String t=VoiceCommands.fold(raw);
        if(blocked(t))return "";
        if(t.matches(".*\\b(?:canli veri(?:ler|leri|ye)?|live data|data stream|dati in tempo reale|messwerte|messwertblock)\\b.*"))return "live_data";
        if(t.matches(".*\\b(?:hata kod[au]?(?:lari|larini|larina|u)?|ariza kod(?:lari|larini|larina|u)?|dtc|fault codes|read codes|codici guasto|fehlercodes|fehlerspeicher)\\b.*"))return "fault_codes";
        if(t.matches(".*\\b(?:ecu bilgisi|ecu information|system information|sistem bilgisi|version information|steuergerateinformationen|informazioni ecu)\\b.*"))return "ecu_info";
        if(t.matches(".*\\b(?:sistem secimi|sistem sec|system selection|system select|selezione sistema|steuergerateauswahl)\\b.*"))return "system_selection";
        if(t.matches(".*\\b(?:arac secimi|arac sec|vehicle selection|vehicle select|selezione veicolo|fahrzeugauswahl)\\b.*"))return "vehicle_selection";
        if(t.matches(".*\\b(?:marka secimi|marka sec|brand selection|select brand|selezione marca|markenauswahl)\\b.*"))return "brand_selection";
        return "";
    }
    static boolean matches(String command,String label){
        String f=safeFamily(command);return !f.isEmpty()&&f.equals(safeFamily(label))&&!blocked(label);
    }
}

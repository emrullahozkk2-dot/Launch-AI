package com.emo.launchai;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative aliases for common offline Turkish recognition errors. */
final class VoiceCommands {
    private static final Pattern WAKE = Pattern.compile(
        "^\\s*(?:(?:hey|hay|ey|he|hi)\\s+)?(?:asistan|asistent|asisten|asistın|cudi|cüdi|judi|kudi|çudi|cuti|cudy|gudi|güdi)(?=$|[\\s,.!?])",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    static String afterWake(String raw) {
        Matcher m = WAKE.matcher(raw.trim());
        return m.find() ? raw.trim().substring(m.end()).replaceFirst("^[\\s,.!?]+", "") : null;
    }

    static String fold(String raw) {
        String s = Normalizer.normalize(raw.toLowerCase(new Locale("tr", "TR")), Normalizer.Form.NFD);
        return s.replaceAll("\\p{M}+", "").replace('ı', 'i')
            .replaceAll("[^a-z0-9]+", " ").trim().replaceAll(" +", " ");
    }

    static boolean sleepCommand(String raw) {
        return fold(raw).matches("(?:asistan )?(bekle|uyu|sohbeti bitir|sohbeti kapat|dinlemeyi durdur|sus|dur|sessiz ol|sus artik)");
    }

    static String localAction(String raw){
        String t=fold(raw);
        if(sleepCommand(raw))return "sleep";
        if(localDiagnosis(raw))return "local_diagnosis";
        if(t.matches("(?:geri|geri git|geri don)"))return "back";
        if(t.matches("ana ekran(?:a (?:git|don))?"))return "home";
        if(t.matches(".*\\b(?:launch|lanc|lunch|lonc|launc|layn)\\b.*\\b(?:ac|baslat|calistir)\\b.*"))return "open_launch";
        if(t.matches(".*\\b(?:hata|ariza|dtc) (?:kodlarini|kodlari|kodunu|kodu|listesini|listesi)? ?(?:oku|goster|listele)\\b.*"))return "read_faults";
        return "";
    }
    static boolean explicitNavigation(String raw){
        String t=fold(raw);
        return !t.matches(".*\\b(nedir|neden|nasil|ne demek|acikla)\\b.*") && t.matches(".*\\b(ac|gir|sec|git|goster|baslat|girelim|acalim)\\b.*");
    }
    static boolean localDiagnosis(String raw) {
        String t = fold(raw);
        if (t.matches(".*\\b(nedir|neden|nasil|ne demek|acikla)\\b.*")) return false;
        return t.matches("(?:(?:launch|lanc|lunch) )?(?:(?:yerel|local|locale|lokal) (?:tani(?:lama|lamaya|lamayi|lama ya|lama yi| lama| lamaya| lamayi)?|tanimla|tanimlama|teshis|diagnos(?:is|e)|diagnostic|diagnostica))(?: (?:gir|ac|baslat|git|girelim|yap|acalim|menusu|menuye|goster))?(?: lutfen)?");
    }

    static boolean localLabel(String raw) {
        String t = fold(raw);
        return t.matches(".*\\b(?:yerel (?:tani(?:lama)?|teshis)|local diagnos(?:is|e|tics?)|diagnostica locale|lokale diagnose)\\b.*");
    }
}


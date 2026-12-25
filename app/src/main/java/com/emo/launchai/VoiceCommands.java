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
        String t=fold(raw).replaceFirst("^(?:lutfen |cudi |asistan )","").replaceFirst(" lutfen$","");
        if(sleepCommand(raw))return "sleep";
        if(t.matches(".*\\b(?:ekran izlemeyi durdur|ekran kontrolunu durdur)\\b.*"))return "stop_screen";
        if(t.matches(".*\\b(?:ekran izlemeyi baslat|ekran kontrolunu baslat|ekranimi izle)\\b.*"))return "start_screen";
        if(t.matches("(?:asistani|cudiyi|kendini|uygulamayi|asistan) guncelle"))return "update_app";
        if(t.matches("(?:asagi|yukari|saga|sola)(?: (?:kaydir|in|cik|git))?"))return "scroll";
        if(t.matches(".*\\b(?:internetten|internette|webde|web den|webden|arastir|arastirma yap)\\b.*")||(!t.contains("uygulama")&&t.matches(".*\\b(?:haberler|haberleri|haberlerini|guncel haber|son dakika)\\b.*")))return "web_research";
        if(t.matches("(?:(?:araci|arabayi|motoru|obd|obd2) (?:tara|tarama yap)|(?:arac|motor|obd|obd2) taramasi(?: yap| baslat)?)"))return "obd_scan";
        if(t.matches("(?:(?:hata|ariza)(?: kodlarini| kodu| kodlarini|lari|yi)?|kodlari) (?:sil|temizle)"))return "obd_clear";
        if(t.matches("(?:elm(?:327)? |obd )?(?:canli veri(?:leri| degerleri| deger)?|canli degerler(?:i)?)(?: (?:oku|goster|kontrol et|kontrolu yap|yorumla|analiz et))?"))return "live_data";
        if(localDiagnosis(raw))return "local_diagnosis";
        if(t.matches("(?:geri|geri (?:git|don|gec|cik)|bir geri|onceki ekrana (?:git|don|gec))"))return "back";
        if(t.matches("(?:(?:tablet|telefon|android|cihaz) )?ana ekran(?:a|ina|i|ini)?(?: (?:git|don|gec|ac|goster|cik|getir|gecelim|donelim))?")||t.matches("(?:anasayfa|ana sayfa)(?:ya|yi)?(?: (?:git|don|gec|ac|goster))?")||t.matches("home(?: screen)?"))return "home";
        if(t.matches(".*\\b(?:launch|lanc|lunch|lonc|launc|layn|x431|x 431)\\b.*\\b(?:ac|baslat|calistir|gir)\\b.*"))return "open_launch";
        if(t.matches(".*\\b(?:canli veri(?:ler|leri|lerini|ye|lere)?|live data|data stream)\\b.*\\b(?:oku|goster|yorumla|analiz et|incele|degerlendir|acikla)\\b.*"))return "live_data";
        if(t.matches(".*\\b(?:hata|ariza|dtc) (?:kodlarini|kodlari|kodunu|kodu|listesini|listesi)? ?(?:oku|goster|listele)\\b.*")||t.matches(".*\\b(?:hatalari|arizalari|kodlari) (?:oku|listele)\\b.*"))return "read_faults";
        if(t.matches("(?:ekran|ekrani|ekrandakileri|ekrandaki her seyi|ana ekranda her seyi|ekranda her seyi|ana ekran|ana ekrani|bu ekrani|su anki ekrani)(?: (?:oku|goster|incele|anlat|analiz et|kontrol et|gorusunu soyle))")||t.matches(".*\\b(?:ekranda ne var|ekranda ne yaziyor|ekranda ne goruyorsun|ekrani gor|ekrani tara|bu ekranda ne var)\\b.*"))return "read_screen";
        if(!appTarget(raw).isEmpty())return "open_app";
        return "";
    }
    static String appTarget(String raw){
        String t=fold(raw).replaceFirst("^(?:lutfen |cudi |asistan |bana )","").replaceFirst(" lutfen$","");
        if(t.matches(".*\\b(nedir|neden|nasil|ne demek|acikla|hata|ariza|canli veri|kodlama|sil|sifirla|programla|menu|menusu|ekran|tani|tanilama)\\b.*"))return "";
        String candidate=t.replaceFirst("^(?:ac|baslat|calistir) +","").replaceFirst(" +(ac|baslat|calistir|acar misin|acabilir misin)$","");
        if(candidate.equals(t)||candidate.isEmpty())return "";
        candidate=candidate.replaceFirst(" (?:uygulamasini|programini|uygulamayi|programi|uygulama|program)$","");
        return candidate.length()<=80?candidate:"";
    }
    static boolean explicitNavigation(String raw){
        String t=fold(raw);
        return !t.matches(".*\\b(nedir|neden|nasil|ne demek|acikla)\\b.*") && t.matches(".*\\b(ac|gir|sec|git|gec|don|goster|baslat|calistir|girelim|acalim|tikla|dokun|bas|ilerle|kaydir|acar misin|girer misin|secer misin|tiklar misin|basar misin)\\b.*");
    }
    static boolean localDiagnosis(String raw) {
        String t = fold(raw);
        if (t.matches(".*\\b(nedir|neden|nasil|ne demek|acikla)\\b.*")) return false;
        return t.matches("(?:(?:launch|lanc|lunch) )?(?:(?:yerel|local|locale|lokal) (?:tani(?:lama|lamaya|lamayi|lama ya|lama yi| lama| lamaya| lamayi)?|tanimla|tanimlama|teshis|diagnos(?:is|e)|diagnostic|diagnostica))(?: (?:gir|ac|baslat|git|girelim|yap|acalim|menusu|menuye|goster|girer misin|acar misin))?(?: lutfen)?");
    }

    static boolean localLabel(String raw) {
        String t = fold(raw);
        return t.matches(".*\\b(?:yerel (?:tani(?:lama)?|teshis)|local diagnos(?:is|e|tics?)|diagnostica locale|lokale diagnose)\\b.*");
    }
}


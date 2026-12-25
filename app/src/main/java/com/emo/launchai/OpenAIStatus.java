package com.emo.launchai;
/** User-facing diagnostics; never echo raw server bodies which may contain secrets. */
final class OpenAIStatus {
    static boolean fallbackEligible(int status){return status==404;}
    static String normalizeKey(String key){
        if(key==null)return "";
        String s=key.trim();
        if(s.regionMatches(true,0,"Bearer ",0,7))s=s.substring(7).trim();
        return s.replaceAll("\\s+","");
    }
    static boolean plausibleKey(String key){return key!=null&&key.startsWith("sk-")&&!key.startsWith("sk-ant-")&&key.matches("[a-zA-Z0-9_-]{20,512}");}
    static boolean validModel(String model){return model!=null&&model.matches("[a-zA-Z0-9._-]{1,100}");}
    static String error(int status,String code){
        if(status==401)return "OpenAI 401: API anahtarı geçersiz, iptal edilmiş veya yetkisiz.";
        if(status==403)return "OpenAI 403: Proje/anahtar izinlerini ve model erişimini kontrol et.";
        if(status==404||"model_not_found".equals(code))return "OpenAI 404: Seçili model bulunamadı veya bu projede erişim yok.";
        if(status==429){
            if("insufficient_quota".equals(code)||"credit_balance_exhausted".equals(code)||"billing_hard_limit_reached".equals(code))
                return "OpenAI 429: API kredisi veya kullanım bütçesi yetersiz.";
            return "OpenAI 429: İstek sınırı aşıldı. Biraz bekle ve tekrar dene.";
        }
        if(status>=500)return "OpenAI "+status+": Hizmet geçici olarak yanıt veremiyor. Biraz sonra tekrar dene.";
        if(status==400)return "OpenAI 400: Model veya istek ayarı uyumsuz. Model adını kontrol et.";
        return "OpenAI HTTP "+status+": İstek tamamlanamadı.";
    }
    static String empty(String finish){
        if("length".equals(finish))return "OpenAI: Yanıt token sınırına ulaştı. Daha kısa bir soru sor veya modeli değiştir.";
        if("content_filter".equals(finish))return "OpenAI: Yanıt içerik filtresi nedeniyle tamamlanmadı.";
        return "OpenAI boş yanıt döndürdü.";
    }
}


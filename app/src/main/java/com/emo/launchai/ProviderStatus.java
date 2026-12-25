package com.emo.launchai;
final class ProviderStatus {
    static final String GEMINI="gemini", GROQ="groq", OPENAI="openai", ANTHROPIC="anthropic", OFFLINE="offline";
    static final String LIVE_MODEL="gemini-live-1", FLASH_MODEL="gemini-3.8-flash", FLASH_FALLBACK="gemini-3.5-flash-lite", GROQ_MODEL="openai/gpt-oss-20b";
    static String label(String p){switch(p){case GEMINI:return "Gemini";case GROQ:return "Groq";case OPENAI:return "OpenAI";case ANTHROPIC:return "Anthropic";default:return "Vosk";}}
    // Google AI Studio now creates authorization keys with the AQ. prefix.
    // Syntax checks are local only; Google's response determines actual validity.
    static String normalizeKey(String input){
        if(input==null)return "";
        String k=input.trim().replaceAll("[\\s\\u00a0\\u200b\\ufeff]","");
        if(k.length()>=2&&((k.startsWith("\"")&&k.endsWith("\""))||(k.startsWith("'")&&k.endsWith("'"))))k=k.substring(1,k.length()-1);
        return k;
    }
    static boolean validKey(String p,String k){
        if(k==null||k.length()<20||k.length()>2048)return false;
        if(GEMINI.equals(p))return k.matches("AIza[A-Za-z0-9_-]+")||k.matches("AQ\\.[A-Za-z0-9_.~+/=-]+");
        return GROQ.equals(p)&&k.matches("gsk_[A-Za-z0-9_-]+");
    }
    static String error(String p,int n){return error(p,n,"");}
    static String error(String p,int n,String reason){
        String prefix=label(p)+" "+n+": ";
        if(GEMINI.equals(p)){
            switch(reason){
                case "API_KEY_INVALID":case "API_KEY_EXPIRED":case "ACCESS_TOKEN_TYPE_UNSUPPORTED":
                    return prefix+reason+" — Google anahtarı kabul etmedi. AI Studio'dan tam anahtarı tekrar kopyala; yeni anahtarın etkinleşmesi için bir dakika bekle.";
                case "API_KEY_SERVICE_BLOCKED":case "API_KEY_HTTP_REFERRER_BLOCKED":case "API_KEY_ANDROID_APP_BLOCKED":case "API_KEY_IP_ADDRESS_BLOCKED":
                    return prefix+"Google API anahtarı kısıtlaması. Gemini API ve uygulama izinlerini kontrol et.";
                case "SERVICE_DISABLED":return prefix+"Google Cloud projesinde Gemini API etkin değil.";
                case "BILLING_DISABLED":return prefix+"Projenin kullanım/ödeme koşulları sağlanmıyor. AI Studio proje ve ücretsiz kota durumunu kontrol et.";
            }
        }
        switch(n){case 400:return prefix+"İstek biçimi veya model parametresi geçersiz. Anahtar doğrulama testini ayrı yap.";
        case 401:return prefix+"Kimlik doğrulaması başarısız. Yeni anahtar için bir dakika bekle ve tekrar dene.";
        case 403:return prefix+"API anahtarı yetkisiz veya proje erişimi kısıtlı. Proje izinlerini kontrol et.";
        case 404:return prefix+"Model veya API erişimi bulunamadı.";
        case 429:return prefix+"Kullanım kotası veya hız sınırı doldu; daha sonra dene.";
        case 1008:return prefix+"Canlı model veya proje izni reddedildi. Önce ayrı anahtar testini çalıştır.";
        case 1011:case 500:case 502:case 503:return prefix+"Sunucu geçici olarak kullanılamıyor.";
        default:return prefix+"Bağlantı tamamlanamadı. İnternet ve API ayarlarını kontrol et.";}
    }
    static boolean fallbackEligible(int code){return code==404||code==500||code==502||code==503||code==504;}
    static byte[] pcm16(short[] s,int count){byte[] b=new byte[count*2];for(int i=0;i<count;i++){b[2*i]=(byte)s[i];b[2*i+1]=(byte)(s[i]>>8);}return b;}
}

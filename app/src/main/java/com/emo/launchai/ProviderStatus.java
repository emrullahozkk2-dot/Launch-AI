package com.emo.launchai;
final class ProviderStatus {
    static final String GEMINI="gemini", GROQ="groq", OPENAI="openai", ANTHROPIC="anthropic", OFFLINE="offline";
    static final String LIVE_MODEL="gemini-live-1", FLASH_MODEL="gemini-3.8-flash", GROQ_MODEL="openai/gpt-oss-20b";
    static String label(String p){switch(p){case GEMINI:return "Gemini";case GROQ:return "Groq";case OPENAI:return "OpenAI";case ANTHROPIC:return "Anthropic";default:return "Vosk";}}
    static boolean validKey(String p,String k){return k!=null&&k.matches("[A-Za-z0-9_-]{20,300}")&&(p.equals(GEMINI)?!k.startsWith("sk-")&&!k.startsWith("gsk_"):p.equals(GROQ)&&k.startsWith("gsk_"));}
    static String error(String p,int n){
        String prefix=label(p)+" "+n+": ";
        switch(n){case 400:return prefix+"İstek veya API anahtarı geçersiz. Anahtarı ve model erişimini kontrol et.";
        case 401:case 403:return prefix+"API anahtarı geçersiz veya yetkisiz. Proje izinlerini kontrol et.";
        case 404:return prefix+"Model veya API erişimi bulunamadı.";
        case 429:return prefix+"Kullanım kotası veya hız sınırı doldu; daha sonra dene.";
        case 1008:return prefix+"Canlı model veya proje izni reddedildi. API anahtarını ve kotayı kontrol et.";
        case 1011:case 500:case 502:case 503:return prefix+"Sunucu geçici olarak kullanılamıyor.";
        default:return prefix+"Bağlantı tamamlanamadı. İnternet ve API ayarlarını kontrol et.";}
    }
    static byte[] pcm16(short[] s,int count){byte[] b=new byte[count*2];for(int i=0;i<count;i++){b[2*i]=(byte)s[i];b[2*i+1]=(byte)(s[i]>>8);}return b;}
}

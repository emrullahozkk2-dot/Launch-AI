package com.emo.launchai;

/** Stable, privacy-safe diagnostics. Never expose raw provider messages or API keys. */
final class RealtimeStatus {
    static final String DEFAULT_MODEL="gpt-realtime-2.1-mini";
    static final String LEGACY_MODEL="gpt-realtime";
    static boolean modelAllowed(String model){
        return DEFAULT_MODEL.equals(model)||"gpt-realtime-2.1".equals(model)||LEGACY_MODEL.equals(model)||"gpt-realtime-mini".equals(model)||"gpt-realtime-1.5".equals(model);
    }
    static String safeCode(String s){return s!=null&&s.matches("[a-zA-Z0-9_.-]{1,90}")&&!s.startsWith("sk-")?s:"";}
    static String safeParam(String s){return s!=null&&s.matches("session(?:\\.[a-zA-Z0-9_]+){1,6}")?s:"";}
    static boolean modelUnavailable(int http,String code){return http==404||"model_not_found".equals(code)||"model_not_supported".equals(code)||"unsupported_model".equals(code);}
    static boolean configurationError(String code,String param){
        return "unknown_parameter".equals(code)||"invalid_value".equals(code)||"invalid_type".equals(code)||"unsupported_value".equals(code)||"invalid_request_error".equals(code)&&!safeParam(param).isEmpty();
    }
    static boolean benign(String code){
        return "response_cancel_not_active".equals(code)||"response_not_found".equals(code)||"conversation_already_has_active_response".equals(code)||"input_audio_buffer_commit_empty".equals(code);
    }
    static String describe(int http,String rawCode,String rawParam){
        String code=safeCode(rawCode),param=safeParam(rawParam);
        if(http==401||"invalid_api_key".equals(code)||"invalid_authentication".equals(code))return "RT-401: OpenAI anahtarı geçersiz veya yetkisiz.";
        if(http==403||"permission_denied".equals(code)||"insufficient_permissions".equals(code))return "RT-403: API projesinin canlı ses modeline erişim izni yok.";
        if(modelUnavailable(http,code))return "RT-404: Canlı ses modeli bulunamadı veya erişimin yok.";
        if("insufficient_quota".equals(code)||"billing_hard_limit_reached".equals(code)||"credit_balance_exhausted".equals(code))return "RT-429: OpenAI API bakiyesi/bütçesi yetersiz.";
        if(http==429||"rate_limit_exceeded".equals(code))return "RT-429: API kullanım sınırı aşıldı veya canlı ses planın desteklenmiyor. API kullanım ve fatura ayarlarını kontrol et.";
        if(http>=500||"server_error".equals(code))return "RT-5XX: OpenAI geçici hizmet hatası. Tekrar dene.";
        if("session_expired".equals(code))return "RT-SESSION: Canlı ses oturumu sona erdi; yeniden uyandır.";
        if(configurationError(code,param)||http==400)return "RT-400: Canlı ses oturum ayarı reddedildi"+(param.isEmpty()?"":" ("+param+")")+(code.isEmpty()?"":": "+code)+".";
        return "RT-SERVICE"+(http>0?" HTTP "+http:"")+(code.isEmpty()?"":": "+code)+(param.isEmpty()?"":" ("+param+")")+".";
    }
    private RealtimeStatus(){}
}

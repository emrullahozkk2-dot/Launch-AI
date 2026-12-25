package com.emo.launchai;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Shared API client for normal conversation, diagnostics, and connection testing. */
final class OpenAIClient {
    static final String DEFAULT_MODEL="gpt-6.2-sol";
    static final class Result {
        final String text; final boolean error;
        Result(String text,boolean error){this.text=text;this.error=error;}
    }
    static Result request(String key,String model,String system,String user,boolean test){
        if(key==null||key.trim().isEmpty())return new Result("OpenAI API anahtarı kayıtlı değil.",true);
        if(!OpenAIStatus.validModel(model))return new Result("Geçerli OpenAI model adı gir.",true);
        HttpURLConnection c=null;
        try{
            JSONObject body=new JSONObject().put("model",model).put("max_completion_tokens",test?800:3000).put("store",false);
            if(model.equals("gpt-6.2-sol"))body.put("reasoning_effort","low");
            JSONArray messages=new JSONArray();
            messages.put(new JSONObject().put("role","developer").put("content",system));
            messages.put(new JSONObject().put("role","user").put("content",user));
            body.put("messages",messages);
            c=(HttpURLConnection)new URL("https://api.openai.com/v1/chat/completions").openConnection();
            c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setDoOutput(true);
            c.setConnectTimeout(15000);c.setReadTimeout(90000);
            c.setRequestProperty("Content-Type","application/json");
            c.setRequestProperty("Authorization","Bearer "+key.trim());
            try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int status=c.getResponseCode();
            if(status<200||status>=300){
                String code="";
                try{JSONObject error=new JSONObject(read(c.getErrorStream())).optJSONObject("error");if(error!=null)code=error.optString("code","");}catch(Exception ignored){}
                return new Result(OpenAIStatus.error(status,code),true);
            }
            JSONArray choices=new JSONObject(read(c.getInputStream())).optJSONArray("choices");
            if(choices==null||choices.length()==0)return new Result("OpenAI boş yanıt döndürdü.",true);
            JSONObject choice=choices.getJSONObject(0),msg=choice.optJSONObject("message");
            String answer=msg==null?"":msg.optString("content","").trim();
            if(answer.isEmpty()||answer.equals("null"))return new Result(OpenAIStatus.empty(choice.optString("finish_reason","")),true);
            return new Result(answer,false);
        }catch(SocketTimeoutException e){return new Result("OpenAI: Bağlantı veya yanıt zaman aşımı. İnternet bağlantısını kontrol et.",true);}
        catch(UnknownHostException e){return new Result("OpenAI: Sunucuya ulaşılamıyor. İnternet veya DNS bağlantısını kontrol et.",true);}
        catch(javax.net.ssl.SSLException e){return new Result("OpenAI: Güvenli TLS bağlantısı kurulamadı. Tablet tarihini ve sistem güncellemesini kontrol et.",true);}
        catch(Exception e){return new Result("OpenAI: Bağlantı veya yanıt işleme hatası ("+e.getClass().getSimpleName()+").",true);}
        finally{if(c!=null)c.disconnect();}
    }
    private static String read(InputStream is)throws IOException{
        if(is==null)return "";
        StringBuilder text=new StringBuilder();char[] buffer=new char[4096];
        try(java.io.Reader in=new InputStreamReader(is,StandardCharsets.UTF_8)){
            int n;while((n=in.read(buffer))!=-1){if(text.length()+n>1000000)throw new IOException("Yanıt çok büyük.");text.append(buffer,0,n);}
        }
        return text.toString();
    }
}

package com.emo.launchai;
import android.content.Context;
import android.media.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import static com.emo.launchai.Providers.obj;

/** Gemini-only spoken fallback when the device has no functioning Turkish TTS. */
final class CloudSpeech {
    interface Callback {void started();void done(String error);}
    private final Context context;
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile int generation;
    private MediaPlayer player;private File currentFile;
    CloudSpeech(Context c){context=c;}
    void stop(){generation++;release();}
    private void release(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}if(currentFile!=null){currentFile.delete();currentFile=null;}}
    void speak(String text,Callback cb){
        stop();final int g=generation;
        new Thread(()->{
            File file=null;HttpURLConnection conn=null;String error=null;
            try{
                if(!ProviderStatus.GEMINI.equals(Providers.selected(context)))throw new IOException("Türkçe cihaz ses motoru hazır değil. Gemini veya Türkçe TTS kur.");
                String key=Providers.key(context,ProviderStatus.GEMINI);
                if(!ProviderStatus.validKey(ProviderStatus.GEMINI,key))throw new IOException("Gemini anahtarı yok.");
                JSONObject body=obj("contents",new JSONArray().put(obj("parts",new JSONArray().put(obj("text",text,"speechMetadata",obj("style","calm, clear, slightly robotic, low-pitched Turkish speech"))))),
                    "generationConfig",obj("responseModalities",new JSONArray().put("AUDIO"),"speechConfig",obj("voiceConfig",obj("prebuiltVoiceConfig",obj("voiceName","Kore")))));
                conn=(HttpURLConnection)new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-tts:generateContent").openConnection();
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(60000);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("x-goog-api-key",key);conn.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
                int code=conn.getResponseCode();if(code!=200){error=ProviderStatus.error(ProviderStatus.GEMINI,code);throw new IOException();}
                ByteArrayOutputStream data=new ByteArrayOutputStream();try(InputStream in=conn.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(data.size()+n>16000000)throw new IOException();data.write(b,0,n);}}
                JSONArray parts=new JSONObject(new String(data.toByteArray(),StandardCharsets.UTF_8)).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
                ByteArrayOutputStream audio=new ByteArrayOutputStream();String mime="";
                for(int i=0;i<parts.length();i++){JSONObject p=parts.getJSONObject(i).optJSONObject("inlineData");if(p!=null){mime=p.optString("mimeType");audio.write(Base64.decode(p.getString("data"),Base64.DEFAULT));}}
                byte[] bytes=audio.toByteArray();if(bytes.length<44)throw new IOException();
                file=File.createTempFile("cudi-speech-",".wav",context.getCacheDir());
                try(FileOutputStream out=new FileOutputStream(file)){
                    if(bytes[0]=='R'&&bytes[1]=='I'&&bytes[2]=='F'&&bytes[3]=='F')out.write(bytes);
                    else if(mime.toLowerCase(java.util.Locale.ROOT).contains("pcm")||mime.toLowerCase(java.util.Locale.ROOT).contains("l16")){writeWav(out,new RobotPcm().apply(bytes));}
                    else throw new IOException();
                }
            }catch(Exception e){if(error==null)error="Türkçe ses üretilemedi. Gemini TTS erişimini, kotayı ve medya sesini kontrol et.";if(file!=null)file.delete();file=null;}
            finally{if(conn!=null)conn.disconnect();}
            final File f=file;final String fail=error;
            main.post(()->{if(generation!=g){if(f!=null)f.delete();return;}if(f==null){cb.done(fail);return;}
                try{currentFile=f;player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());player.setDataSource(f.getAbsolutePath());player.setVolume(1f,1f);
                    player.setOnPreparedListener(mp->{if(generation==g){cb.started();mp.start();}});
                    player.setOnCompletionListener(mp->{if(generation==g){release();cb.done(null);}});
                    player.setOnErrorListener((mp,w,x)->{if(generation==g){release();cb.done("Tablet ses çıkışı açılamadı.");}return true;});
                    player.prepareAsync();
                }catch(Exception e){release();cb.done("Tablet ses çıkışı açılamadı.");}
            });
        },"cudi-cloud-tts").start();
    }
    private static void writeWav(OutputStream o,byte[] pcm)throws IOException{
        o.write("RIFF".getBytes(StandardCharsets.US_ASCII));le(o,pcm.length+36,4);o.write("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));le(o,16,4);le(o,1,2);le(o,1,2);le(o,24000,4);le(o,48000,4);le(o,2,2);le(o,16,2);o.write("data".getBytes(StandardCharsets.US_ASCII));le(o,pcm.length,4);o.write(pcm);
    }
    private static void le(OutputStream o,int v,int n)throws IOException{for(int i=0;i<n;i++)o.write(v>>(8*i)&255);}
}

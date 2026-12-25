package com.emo.launchai;

import android.media.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import okhttp3.*;
import okio.ByteString;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.emo.launchai.Providers.obj;

/** Native Gemini Live, with the existing echo-cancelled 16 kHz microphone stream. */
final class GeminiVoice implements LiveVoice {
    private final RealtimeVoice.Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final OkHttpClient client=new OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).pingInterval(20,TimeUnit.SECONDS).build();
    private final BlockingQueue<Chunk> queue=new LinkedBlockingQueue<>();
    private final AtomicInteger generation=new AtomicInteger(), queuedBytes=new AtomicInteger();
    private volatile WebSocket socket;
    private volatile AudioTrack track;
    private volatile boolean closed,ready,setupReady,audioReady,muted,playing,busy,drop;
    private volatile boolean testOnly,turnAudio;
    private final String initial;
    private final Thread player;
    private final StringBuffer transcript=new StringBuffer(),inputTranscript=new StringBuffer();
    private final java.util.Set<String> cancelled=java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    GeminiVoice(String key,String initial,RealtimeVoice.Listener listener,boolean testOnly){
        this.listener=listener;this.initial=initial;this.testOnly=testOnly;
        Request req=new Request.Builder().url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent").header("x-goog-api-key",key).build();
        player=new Thread(this::play,"cudi-gemini-audio");player.start();
        socket=client.newWebSocket(req,new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response){socket=ws;if(closed){ws.cancel();return;}configure();}
            @Override public void onMessage(WebSocket ws,String text){receive(text);}
            @Override public void onMessage(WebSocket ws,ByteString bytes){receive(bytes.utf8());}
            @Override public void onFailure(WebSocket ws,Throwable e,Response r){if(!closed)fail(r==null?"Gemini Live: Ağ bağlantısı kurulamadı ("+e.getClass().getSimpleName()+").":ProviderStatus.error(ProviderStatus.GEMINI,r.code(),httpReason(r)));}
            @Override public void onClosing(WebSocket ws,int code,String reason){if(!closed)fail(ProviderStatus.error(ProviderStatus.GEMINI,code));}
            @Override public void onClosed(WebSocket ws,int code,String reason){if(!closed)fail(ProviderStatus.error(ProviderStatus.GEMINI,code));}
        });
        if(closed)socket.cancel();
        main.postDelayed(()->{if(!ready&&!closed)fail("Gemini Live: Oturum veya ses çıkışı zaman aşımı.");},35000);
    }
    private static String httpReason(Response r){try{return Providers.googleReason(new JSONObject(r.peekBody(32768).string()));}catch(Exception ignored){return "";}}
    private void configure(){
        JSONObject tool=obj("name","launch_screen","description","Kullanıcı isteğiyle Launch ekranını oku, hata şemasını göster veya güvenli navigasyon yap. Navigasyon ve hata okuma sonucu yerel sesle verilir; sesle tekrar etme.",
            "parameters",obj("type","OBJECT","properties",obj("action",obj("type","STRING","enum",new JSONArray(java.util.Arrays.asList("screen","fault","obd_report","open_launch","local_diagnosis","read_faults","back","home","sleep"))),"question",obj("type","STRING")),"required",new JSONArray(java.util.Arrays.asList("action","question"))));
        send(obj("setup",obj("model","models/"+ProviderStatus.LIVE_MODEL,
            "generationConfig",obj("responseModalities",new JSONArray().put("AUDIO")),
            "systemInstruction",obj("parts",new JSONArray().put(obj("text",RealtimeVoice.SYSTEM))),
            "tools",new JSONArray().put(obj("functionDeclarations",new JSONArray().put(tool))),
            "inputAudioTranscription",obj(),"outputAudioTranscription",obj())));
    }
    private void send(JSONObject o){WebSocket w=socket;if(!closed&&w!=null&&!w.send(o.toString()))fail("Gemini Live: Bağlantı kesildi.");}
    private synchronized void maybeReady(){
        if(closed||ready||!setupReady||!audioReady)return;
        ready=true;main.post(()->{if(!closed)listener.ready();});
        if(!testOnly)send(obj("realtimeInput",obj("text",initial.trim().isEmpty()?"Cudi uyandı. Kısaca dinlediğini söyle.":initial)));
    }
    public void microphone(short[] samples,int n){
        if(!ready||closed||muted||testOnly)return;
        WebSocket w=socket;if(w==null)return;
        if(w.queueSize()>128000){fail("Gemini Live: İnternet yavaş, ses kuyruğu doldu.");return;}
        send(obj("realtimeInput",obj("audio",obj("mimeType","audio/pcm;rate=16000","data",Base64.encodeToString(ProviderStatus.pcm16(samples,n),Base64.NO_WRAP)))));
    }
    private void receive(String s){
        if(closed)return;
        try{event(new JSONObject(s));}catch(Exception e){fail("Gemini Live: Sunucu yanıtı işlenemedi.");}
    }
    private void event(JSONObject e)throws JSONException{
        if(e.has("setupComplete")){setupReady=true;maybeReady();return;}
        if(e.has("error")){JSONObject err=e.optJSONObject("error");fail(ProviderStatus.error(ProviderStatus.GEMINI,err==null?0:err.optInt("code",0),Providers.googleReason(e)));return;}
        JSONObject cancellation=e.optJSONObject("toolCallCancellation");
        if(cancellation!=null){JSONArray ids=cancellation.optJSONArray("ids");if(ids!=null)for(int i=0;i<ids.length();i++)cancelled.add(ids.optString(i));}
        JSONObject call=e.optJSONObject("toolCall");
        if(call!=null){
            JSONArray calls=call.optJSONArray("functionCalls");
            if(calls!=null)for(int i=0;i<calls.length();i++){
                JSONObject f=calls.getJSONObject(i),args=f.optJSONObject("args");
                String id=f.optString("id"),name=f.optString("name"),action=args==null?"":args.optString("action"),q=args==null?"":args.optString("question");
                main.post(()->{
                    if(closed||cancelled.remove(id))return;
                    if(name.equals("launch_screen")&&action.equals("sleep")){listener.sleep();}
                    String result=name.equals("launch_screen")?listener.tool(action,q):"İzinli olmayan araç.";
                    send(obj("toolResponse",obj("functionResponses",new JSONArray().put(obj("id",id,"name",name,"response",obj("result",result))))));
                });
            }
        }
        JSONObject sc=e.optJSONObject("serverContent");if(sc==null)return;
        if(sc.optBoolean("interrupted")){interrupt(false);drop=false;state(Reader.LISTEN);}
        JSONObject input=sc.optJSONObject("inputTranscription");
        if(input!=null&&!muted){
            String text=input.optString("text");if(!text.trim().isEmpty()){if(text.startsWith(inputTranscript.toString())){inputTranscript.setLength(0);}inputTranscript.append(text);main.post(()->{if(!closed)listener.heard(text);});}
            if(input.optBoolean("finished"))completeInput();
        }
        JSONObject output=sc.optJSONObject("outputTranscription");
        if(output!=null&&!drop&&!muted)transcript.append(output.optString("text"));
        JSONObject turn=sc.optJSONObject("modelTurn");
        if(turn!=null&&!drop&&!muted){
            JSONArray parts=turn.optJSONArray("parts");
            if(parts!=null)for(int i=0;i<parts.length();i++){
                JSONObject p=parts.getJSONObject(i),data=p.optJSONObject("inlineData");
                if(data==null)data=p.optJSONObject("inline_data");
                if(!p.optBoolean("thought")&&p.has("text")&&output==null)transcript.append(p.optString("text"));
                if(data!=null&&(data.optString("mimeType",data.optString("mime_type")).toLowerCase(java.util.Locale.ROOT).startsWith("audio/pcm")||data.optString("mimeType",data.optString("mime_type")).toLowerCase(java.util.Locale.ROOT).startsWith("audio/l16"))){
                    byte[] pcm=Base64.decode(data.getString("data"),Base64.DEFAULT);
                    if(queuedBytes.addAndGet(pcm.length)>2880000){fail("Gemini Live: Ses yanıtı çok uzun.");return;}
                    turnAudio=true;queue.offer(new Chunk(pcm,generation.get()));playing=true;busy=true;state(Reader.SPEAK);
                }
            }
        }
        if(sc.optBoolean("turnComplete")){
            if(!muted)completeInput();else inputTranscript.setLength(0);
            String answer=transcript.toString().trim();transcript.setLength(0);
            boolean hadAudio=turnAudio;turnAudio=false;
            if(!drop&&!muted&&!answer.isEmpty())main.post(()->{if(!closed){if(hadAudio)listener.answer(answer);else listener.silentAnswer(answer);}});
            busy=false;drop=false;if(!playing)state(Reader.LISTEN);
        }
    }
    private void completeInput(){String text=inputTranscript.toString().trim();inputTranscript.setLength(0);if(!text.isEmpty())main.post(()->{if(!closed&&!muted)listener.completedSpeech(text);});}
    private void state(int s){main.post(()->{if(!closed)listener.state(s);});}
    public boolean isBusy(){return playing||busy;}
    public void localSpeech(boolean active){
        if(closed||muted==active)return;
        muted=active;
        if(active){interrupt(true);if(setupReady)send(obj("realtimeInput",obj("audioStreamEnd",true)));}
        else drop=false;
    }
    public synchronized void interrupt(boolean cancel){
        drop=cancel;turnAudio=false;if(cancel)inputTranscript.setLength(0);generation.incrementAndGet();queue.clear();queuedBytes.set(0);transcript.setLength(0);
        AudioTrack t=track;if(t!=null)try{t.pause();t.flush();t.play();}catch(Exception ignored){}
        playing=false;busy=false;
    }
    private void play(){
        AudioTrack t=null;
        try{
            int rate=24000;
            for(int candidate:new int[]{24000,48000,44100,16000}){
                try{
                    int min=AudioTrack.getMinBufferSize(candidate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
                    if(min<=0)continue;
                    t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(candidate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                        .setBufferSizeInBytes(Math.max(min,candidate/5)).setTransferMode(AudioTrack.MODE_STREAM).build();
                    if(t.getState()==AudioTrack.STATE_INITIALIZED){t.setVolume(1f);t.play();rate=candidate;break;}
                }catch(Exception ignored){}
                if(t!=null){try{t.release();}catch(Exception ignored){}t=null;}
            }
            if(t==null)throw new IllegalStateException("AudioTrack");
            track=t;RobotPcm robot=new RobotPcm();PlaybackPcm resample=new PlaybackPcm(rate);audioReady=true;maybeReady();
            int gen=generation.get();int frames=0;int origin=t.getPlaybackHeadPosition();
            while(!closed){
                if(gen!=generation.get()){gen=generation.get();frames=0;origin=t.getPlaybackHeadPosition();resample=new PlaybackPcm(rate);}
                Chunk c=queue.poll(70,TimeUnit.MILLISECONDS);
                if(c==null){if(playing&&!busy&&t.getPlaybackHeadPosition()-origin>=frames){playing=false;state(Reader.LISTEN);}continue;}
                queuedBytes.updateAndGet(v->Math.max(0,v-c.data.length));
                if(c.gen!=generation.get())continue;
                if(gen!=c.gen){gen=c.gen;frames=0;origin=t.getPlaybackHeadPosition();resample=new PlaybackPcm(rate);}
                byte[] audio=resample.convert(robot.apply(c.data));
                for(int pos=0;pos<audio.length&&!closed&&gen==generation.get();){
                    int n=t.write(audio,pos,Math.min(960,audio.length-pos),AudioTrack.WRITE_NON_BLOCKING);
                    if(n<0)throw new IllegalStateException();
                    if(n==0){Thread.sleep(5);continue;}pos+=n;frames+=n/2;
                }
            }
        }catch(InterruptedException ignored){}catch(Exception e){if(!closed)fail("Gemini Live: Tablet ses çıkışı açılamadı.");}
        finally{track=null;if(t!=null)try{t.release();}catch(Exception ignored){}}
    }
    private static final class Chunk{final byte[] data;final int gen;Chunk(byte[] d,int g){data=d;gen=g;}}
    private void fail(String why){synchronized(this){if(closed)return;close();}main.post(()->listener.failed(why));}
    public synchronized void close(){
        if(closed)return;closed=true;ready=false;playing=false;busy=false;queue.clear();generation.incrementAndGet();
        WebSocket w=socket;if(w!=null)w.cancel();if(player!=null)player.interrupt();client.dispatcher().executorService().shutdown();client.connectionPool().evictAll();
    }
}

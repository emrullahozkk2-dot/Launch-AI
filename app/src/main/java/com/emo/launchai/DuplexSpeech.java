package com.emo.launchai;

import android.media.AudioRecord;
import android.media.AudioFormat;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.os.Handler;
import android.os.Looper;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import java.io.IOException;

/** One continuous microphone stream, including during assistant audio playback. */
final class DuplexSpeech {
    private final Recognizer recognizer;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioRecord record;
    private AcousticEchoCanceler aec;
    private NoiseSuppressor ns;
    private volatile boolean running, paused;
    volatile boolean nearVoice=true;
    private final VoiceGate gate=new VoiceGate();
    interface AudioSink { void audio(short[] pcm,int n); }
    volatile AudioSink sink;
    private Thread thread;
    final boolean echoCancellation;
    DuplexSpeech(Recognizer r,int rate) throws IOException {
        recognizer=r;
        int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(min<=0)throw new IOException("Mikrofon 16 kHz desteklemiyor.");
        AudioRecord candidate=null;
        for(int source:new int[]{MediaRecorder.AudioSource.VOICE_COMMUNICATION,MediaRecorder.AudioSource.VOICE_RECOGNITION,MediaRecorder.AudioSource.MIC}){
            try{
                candidate=new AudioRecord(source,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,rate/2));
                if(candidate.getState()==AudioRecord.STATE_INITIALIZED){candidate.startRecording();if(candidate.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)break;}
            }catch(RuntimeException ignored){}
            if(candidate!=null){try{candidate.stop();}catch(RuntimeException ignored){}candidate.release();candidate=null;}
        }
        if(candidate==null)throw new IOException("Mikrofon açılamadı.");
        record=candidate;
        boolean echo=false;
        try{if(AcousticEchoCanceler.isAvailable()){aec=AcousticEchoCanceler.create(record.getAudioSessionId());if(aec!=null){aec.setEnabled(true);echo=aec.getEnabled();}}}catch(RuntimeException ignored){}
        try{if(NoiseSuppressor.isAvailable()){ns=NoiseSuppressor.create(record.getAudioSessionId());if(ns!=null)ns.setEnabled(true);}}catch(RuntimeException ignored){}
        echoCancellation=echo;
    }
    boolean startListening(RecognitionListener listener){
        if(running)return false;
        try{if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)record.startRecording();if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)return false;}
        catch(RuntimeException e){return false;}
        running=true;
        thread=new Thread(()->{
            short[] pcm=new short[640];String previous="";
            try{
                while(running){
                    int n=record.read(pcm,0,pcm.length);if(!running)break;
                    if(n<0)throw new IOException("Mikrofon okuma hatası "+n);
                    if(n==0||paused)continue;
                    boolean accepted=gate.allow(pcm,n,nearVoice);
                    if(!accepted)java.util.Arrays.fill(pcm,0,n,(short)0);
                    VoiceService.micLevel=accepted?gate.level:0;
                    AudioSink target=sink;if(target!=null)target.audio(pcm,n);
                    if(recognizer.acceptWaveForm(pcm,n)){
                        String result=recognizer.getResult();previous="";main.post(()->{if(running)listener.onResult(result);});
                    }else{
                        String partial=recognizer.getPartialResult();
                        if(!partial.equals(previous)){previous=partial;main.post(()->{if(running)listener.onPartialResult(partial);});}
                    }
                }
            }catch(Exception e){main.post(()->{if(running)listener.onError(e);});}
        },"cudi-duplex");
        thread.start();return true;
    }
    void setPause(boolean p){paused=p;}
    void stop(){
        running=false;
        try{record.stop();}catch(RuntimeException ignored){}
        if(thread!=null&&thread!=Thread.currentThread())try{thread.join();}catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
    void shutdown(){
        stop();
        if(aec!=null)aec.release();
        if(ns!=null)ns.release();
        record.release();recognizer.close();
    }
}


package com.emo.launchai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.Toast;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;


import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Internetsiz Türkçe ses tanıma ile "Hey Cudi" bekleyen sürekli servis. */
public class VoiceService extends Service implements RecognitionListener {
    static final String MODEL_NAME = "vosk-tr-0.3-verified-v54";
    static final int STATUS_VERSION = 26;
    static final long SESSION_MS = 10 * 60 * 1000L;
    static VoiceService instance;
    static volatile float micLevel;
    private volatile boolean paused;
    private volatile LiveVoice realtime;
    private boolean realtimeTried;
    private long lastRoutedAt;private String lastRouted="";private boolean lastRoutedCloud;
    private long manualUntil;
    static void refreshGate(){VoiceService s=instance;if(s!=null&&s.speech!=null)s.speech.nearVoice=s.getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("near_voice",true);}
    static void touchWake(){VoiceService s=instance;if(s==null)return;if(s.speech==null){Reader.eye(Reader.LOAD);return;}s.manualUntil=SystemClock.elapsedRealtime()+15000;s.handle("hey asistan");}
    boolean wakeOnly(){return getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("wake_only",false);}

    static boolean liveBusy(){VoiceService s=instance;return s!=null&&s.realtime!=null&&s.realtime.isBusy();}
    static void disableLive(){VoiceService s=instance;if(s!=null){s.closeLive();s.realtimeTried=false;}}
    static void keyChanged(){VoiceService s=instance;if(s!=null){s.closeLive();s.realtimeTried=false;s.awakeUntil=0;Reader.resetConversation();Reader.eye(Reader.IDLE);}}
    static void cutLive(){VoiceService s=instance;if(s!=null&&s.realtime!=null)s.realtime.interrupt(true);}
    static void localSpeaking(boolean active){VoiceService s=instance;if(s!=null&&s.realtime!=null)s.realtime.localSpeech(active);}
    private void closeLive(){LiveVoice r=realtime;realtime=null;if(r!=null)r.close();}
    private void tryLive(String initial){
        if(wakeOnly()||realtimeTried||!getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("realtime_enabled",true))return;
        String provider=Providers.selected(this);
        if(!provider.equals(ProviderStatus.GEMINI)&&!provider.equals(ProviderStatus.OPENAI))return;
        String key;
        try{key=Providers.key(this,provider).trim();}catch(Exception e){report("API anahtarı okunamadı. Yeniden kaydet.");return;}
        if(provider.equals(ProviderStatus.OPENAI))key=OpenAIStatus.normalizeKey(key);
        if(!(provider.equals(ProviderStatus.GEMINI)?ProviderStatus.validKey(provider,key):OpenAIStatus.plausibleKey(key))){
            report(ProviderStatus.label(provider)+" API anahtarı eksik veya geçersiz; Vosk ile devam ediliyor.");return;
        }
        realtimeTried=true;
        Reader.eye(Reader.LOAD);Reader.caption("Canlı ses bağlantısı açılıyor...");
        final LiveVoice[] owner=new LiveVoice[1];
        try{
            RealtimeVoice.Listener callback=new RealtimeVoice.Listener(){
                boolean connected;
                boolean current(){return !destroyed&&realtime==owner[0]&&isAwake();}
                public void ready(){if(current()){connected=true;report(ProviderStatus.label(provider)+" • Canlı Türkçe sohbet açık • Vosk yedek");Reader.eye(Reader.LISTEN);}}
                public void failed(String reason){if(current()){closeLive();getSharedPreferences("launchai",MODE_PRIVATE).edit().putString("last_api_error",reason).apply();report(reason+" Vosk ile devam ediliyor.");Reader.eye(Reader.LISTEN);if(reason.startsWith("RT-401")||reason.startsWith("Gemini 401")||reason.startsWith("Gemini 403"))Reader.say(ProviderStatus.label(provider)+" anahtarı kabul edilmedi. Ayarlardan yeni anahtar kaydet. Yerel komutlar kullanılabilir.");else if(!connected&&!initial.trim().isEmpty())Reader.command(initial);else Reader.say(reason+" Yerel sesle devam ediyorum.");}}
                public void state(int state){if(current()&&!Reader.isTalking())Reader.eye(state);}
                public void heard(String text){if(current()){activate();Reader.caption("Duydum: "+text);}}
                public void completedSpeech(String text){if(current())handle(text,true);}
                public String tool(String action,String question){Reader r=Reader.instance;return current()&&r!=null?r.liveTool(action,question):"Ekran okuyucu bağlı değil.";}
                public void answer(String text){if(current()){activate();Reader r=Reader.instance;if(r!=null)r.liveAnswer(text);}}
                public void silentAnswer(String text){if(current()){activate();Reader.say(text);}}
                public void sleep(){ /* Session termination is confirmed through local recognition. */ }
            };
            realtime=owner[0]=provider.equals(ProviderStatus.GEMINI)?new GeminiVoice(key,initial,callback,false):new RealtimeVoice(key,RealtimeStatus.DEFAULT_MODEL,initial,callback);
        }catch(Exception e){closeLive();report("Canlı ses açılamadı. Vosk ile devam ediliyor.");}
    }
    private final Runnable expire = () -> {
        if (!paused && !isAwake()) {
            closeLive();realtimeTried=false;Reader.resetConversation();
            Reader.eye(Reader.IDLE);
            Reader.caption("Sohbet beklemede. Hey Asistan de.");
        }
    };

    Model model;
    DuplexSpeech speech;
    PowerManager.WakeLock wakeLock;
    volatile boolean started;
    volatile boolean destroyed;
    Thread bootThread;
    static final String REPAIR_MODEL = "repair_model";
    volatile long awakeUntil;
    final Handler hh = new Handler(Looper.getMainLooper());
    final Runnable chk = new Runnable() {
        public void run() {
            if (!isAwake()) Updater.check(getApplicationContext(), false);
            hh.postDelayed(this, 20 * 60 * 1000L);
        }
    };

    static boolean isAwake() {
        return instance != null && SystemClock.elapsedRealtime() < instance.awakeUntil;
    }

    static void extendSession() {
        VoiceService s = instance;
        if (s != null && isAwake()) s.activate();
    }

    private void activate() {
        awakeUntil = SystemClock.elapsedRealtime() + SESSION_MS;
        hh.removeCallbacks(expire);
        hh.postDelayed(expire, SESSION_MS + 50);
    }

    static void sleep() {
        VoiceService s = instance;
        if (s != null) {
            s.awakeUntil = 0;
            s.closeLive();s.realtimeTried=false;
            s.hh.removeCallbacks(s.expire);
        }
    }

    static void pause(boolean p) {
        VoiceService s = instance;
        if (s != null) {
            s.paused = p;
            if (s.speech != null) s.speech.setPause(p);
        }
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        instance = this;
        boolean repair = i != null && i.getBooleanExtra(REPAIR_MODEL, false);
        if (repair && started && speech == null) {
            Reader.caption("Ses modeli zaten hazırlanıyor. Lütfen bekle.");
            return START_STICKY;
        }
        if (repair && speech != null) {
            cleanupAudio();
            started = false;
        }
        if (!started) {
            startFg("Cudi hazırlanıyor...");
            started = true;
            paused = false;
            destroyed = false;
            bootThread = new Thread(() -> boot(repair), "cudi-model");
            bootThread.start();
        } else {
            startFg(speech == null ? "Ses modeli hazırlanıyor..." : "Cudi dinliyor");
        }
        hh.removeCallbacks(chk);
        hh.postDelayed(chk, 45000);
        return START_STICKY;
    }

    void startFg(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("cudi", "Cudi", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "cudi");
        } else {
            b = new Notification.Builder(this);
        }
        Notification n = b.setContentTitle("Cudi").setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, n);
        }
    }

    private void report(String text) {
        if (destroyed || instance != this) return;
        getSharedPreferences("launchai", MODE_PRIVATE).edit().putInt("voice_status_version", STATUS_VERSION).putString("voice_status", text).apply();
        Reader.caption(text);
        hh.post(() -> {
            if (!destroyed && instance == this) startFg(text);
        });
    }

    private void ensureRunning() throws IOException {
        if (destroyed || instance != this || Thread.currentThread().isInterrupted())
            throw new IOException("Ses modeli işlemi durduruldu.");
    }

    void boot(boolean repair) {
        Model opened = null;
        String phase = "ses modeli";
        try {
            synchronized (this) {
                ensureRunning();
                if (wakeLock == null || !wakeLock.isHeld()) {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cudi:voice");
                    wakeLock.setReferenceCounted(false);
                    wakeLock.acquire();
                }
            }

            File dir = new File(getFilesDir(), "vosk");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Model klasörü oluşturulamadı.");
            File md = new File(dir, MODEL_NAME);
            Reader.eye(Reader.LOAD);
            report("v1.0.0 — APK içindeki 13 Türkçe model dosyası kontrol ediliyor...");
            java.util.List<VoiceModelStore.Entry> entries = VoiceModelStore.manifest(path -> getAssets().open(path));
            if (!repair && VoiceModelStore.verified(md, entries, this::ensureRunning)) {
                try {
                    opened = new Model(md.getAbsolutePath());
                } catch (Exception cachedError) {
                    report("Önceki ses modeli açılamadı. APK içindeki model yeniden kuruluyor...");
                }
            }
            if (opened == null) {
                ensureRunning();
                phase = "model kurulumu / onarım";
                if (dir.getUsableSpace() > 0 && dir.getUsableSpace() < VoiceModelStore.MODEL_BYTES + 5L * 1024 * 1024)
                    throw new IOException("V54-I03: yaklaşık 65 MB boş alan gerekli.");
                installModel(dir, md, entries);
                ensureRunning();
                phase = "yeni model yükleme";
                report("Türkçe ses modeli yükleniyor...");
                opened = new Model(md.getAbsolutePath());
            }

            phase = "mikrofon";
            synchronized (this) {
                ensureRunning();
                model = opened;
                opened = null;
                Recognizer r = new Recognizer(model, 16000.0f);
                try { speech = new DuplexSpeech(r, 16000); } catch (Exception e) { r.close(); throw e; }
                speech.nearVoice=getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("near_voice",true);
                speech.sink=(pcm,n)->{LiveVoice live=realtime;if(live!=null)live.microphone(pcm,n);};
                if (!speech.startListening(this)) throw new IOException("Mikrofon dinlemesi başlatılamadı.");
            }
            Reader.eye(Reader.IDLE);
            report("v1.0.0 — Vosk Türkçe hazır. Hey Asistan de. Yankı engelleme: "+(speech.echoCancellation?"açık":"yazılım filtresi"));
            // Remove only the previous model after the new recognizer is running.
            VoiceModelStore.deleteTree(new File(dir, "vosk-model-small-tr-0.3"));
        } catch (Exception | LinkageError e) {
            if (opened != null) opened.close();
            cleanupAudio();
            started = false;
            if (!destroyed && instance == this) {
                Reader.eye(Reader.ERR);
                String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                report("v1.0.0 ses hatası (" + phase + "): " + detail +
                    ". Ses modelini onar seçeneğini dene.");
            }
        }
    }

    void installModel(File dir, File target, java.util.List<VoiceModelStore.Entry> entries) throws IOException {
        File tmp = File.createTempFile("cudi-model-v54-", ".tmp", dir);
        if (!tmp.delete() || !tmp.mkdirs()) throw new IOException("V54-I04: geçici model klasörü oluşturulamadı.");
        try {
            report("APK içindeki Türkçe model dosyaları kuruluyor (internet gerekmez)...");
            VoiceModelStore.copy(path -> getAssets().open(path), tmp, entries, this::ensureRunning,
                    (done, total, name) -> report("Türkçe model: " + done + "/" + total + " — " + name));
            synchronized (this) {
                ensureRunning();
                VoiceModelStore.install(tmp, target);
            }
        } finally {
            VoiceModelStore.deleteTree(tmp);
        }
    }

    private synchronized void cleanupAudio() {
        closeLive();realtimeTried=false;
        if (speech != null) {
            try { speech.stop(); } catch (Exception ignored) {}
            try { speech.shutdown(); } catch (Exception ignored) {}
            speech = null;
        }
        if (model != null) {
            try { model.close(); } catch (Exception ignored) {}
            model = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
    }

    static String norm(String s) {
        return s.toLowerCase(new Locale("tr", "TR")).trim();
    }

    private boolean interruptedTurn;
    private String lastPartial = "";
    private int partialVotes;
    void handle(String text){handle(text,false);}
    void handle(String text,boolean cloud) {
        if(paused)return;
        String rest=VoiceCommands.afterWake(text);
        if(rest==null&&!isAwake())return;
        if(wakeOnly()&&rest==null&&SystemClock.elapsedRealtime()>manualUntil)return;
        if(Reader.instance==null){report("Android ekran okuyucu servisi bağlı değil. Ayarlar > Erişilebilirlik > Launch AI ekran okuyucu aç.");Toast.makeText(this,"Ekran okuyucuyu aç.",Toast.LENGTH_LONG).show();return;}
        String command=rest==null?text:rest;
        String action=FaultSession.readRequest(command)?"read_faults":VoiceCommands.localAction(command);
        if(cloud&&action.isEmpty()&&!VoiceCommands.explicitNavigation(command))return;
        if(!action.isEmpty()||VoiceCommands.explicitNavigation(command)){
            String identity=action.isEmpty()?VoiceCommands.fold(command):action.equals("open_app")?action+":"+VoiceCommands.appTarget(command):action.equals("web_research")?action+":"+VoiceCommands.fold(command):action;
            long now=SystemClock.elapsedRealtime();
            if(lastRoutedCloud!=cloud&&identity.equals(lastRouted)&&now-lastRoutedAt<3500)return;
            lastRouted=identity;lastRoutedCloud=cloud;lastRoutedAt=now;
        }
        boolean wasInterrupt=interruptedTurn||Reader.isTalking()||liveBusy();
        if(Reader.isTalking()&&!SpeechTurn.interrupt(command,Reader.spokenText()))return;
        if(wasInterrupt&&VoiceCommands.fold(command).matches("(dur|bekle|sus|bir dakika|dinle|yeter)")){
            Reader.interruptNow();activate();Reader.eye(Reader.LISTEN);return;
        }
        if(action.equals("sleep")){sleep();Reader.command("sohbeti bitir");return;}
        boolean fresh=!isAwake();
        if(fresh){Reader.resetConversation();realtimeTried=false;}
        activate();
        if(wakeOnly()&&!command.trim().isEmpty())manualUntil=0;
        // Never allow the live model to swallow a deterministic device command.
        if(!action.isEmpty()||VoiceCommands.explicitNavigation(command)||VoiceCommands.fold(command).matches(".*\\b(ekran izin testi|ekran erisim testi|ekrani kontrol et)\\b.*")){
            if(wasInterrupt)Reader.interruptNow();
            if(realtime!=null)realtime.localSpeech(true);
            Reader.eye(Reader.THINK);Reader.command(command);return;
        }
        if(realtime!=null&&!Reader.isTalking()&&!interruptedTurn)return;
        if(Reader.isTalking())Reader.interruptNow();
        interruptedTurn=false;
        if(!realtimeTried&&!Reader.isTalking()){
            tryLive(command);
            if(realtime!=null){Reader.scheduleFaultScan();return;}
        }
        Reader.eye(Reader.LISTEN);
        if(command.trim().isEmpty()){Reader.say("Buyur, seni dinliyorum.");Reader.scheduleFaultScan();}
        else Reader.command(command);
    }

    @Override
    public void onPartialResult(String h) {
        try {
            String t = norm(new JSONObject(h).optString("partial"));
            if (paused || t.isEmpty()) return;
            if(wakeOnly()&&VoiceCommands.afterWake(t)==null&&SystemClock.elapsedRealtime()>manualUntil)return;
            if(realtime!=null&&!Reader.isTalking())return;
            if (isAwake() && Reader.isTalking()) {
                if (SpeechTurn.interrupt(t, Reader.spokenText()) && (!getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("near_voice",true)||VoiceCommands.afterWake(t)!=null||!VoiceCommands.localAction(t).isEmpty()||VoiceCommands.explicitNavigation(t)||VoiceCommands.fold(t).matches("egr|dpf|abs|bir dakika|dinle|yeter"))) {
                    // One explicit stop word or a stable non-echo partial interrupts immediately.
                    String normalized=VoiceCommands.fold(t);
                    if(normalized.equals(lastPartial)||normalized.startsWith(lastPartial+" "))partialVotes++;
                    else partialVotes=1;
                    lastPartial=normalized;
                    if(partialVotes>=2 || normalized.matches("(dur|bekle|sus|bir dakika|dinle|yeter)") || normalized.contains(" ") || normalized.matches("egr|dpf|abs")){
                        interruptedTurn=true;Reader.interruptNow();if(realtime!=null)realtime.localSpeech(true);Reader.eye(Reader.LISTEN);
                    }
                } else {partialVotes=0;lastPartial="";}
            } else if (isAwake() || VoiceCommands.afterWake(t) != null) Reader.eye(Reader.LISTEN);
        } catch (Exception ignored) {}
    }

    @Override
    public void onResult(String h) {
        try {
            String t = norm(new JSONObject(h).optString("text"));
            if (!t.isEmpty()) handle(t);
        } catch (Exception ignored) {}
        finally { if(interruptedTurn&&realtime!=null&&!Reader.isTalking())realtime.localSpeech(false);partialVotes=0;lastPartial="";interruptedTurn=false; }
    }

    @Override
    public void onFinalResult(String h) {
    }

    @Override
    public void onError(Exception e) {
        Reader.eye(Reader.ERR);
        report("Mikrofon hatası: " + e.getMessage() + ". Mikrofon iznini kontrol edip asistanı yeniden başlat.");
        hh.post(() -> { if (!destroyed && instance == this) { cleanupAudio(); started = false; } });
    }

    @Override
    public void onTimeout() {
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        if (instance == this) instance = null;
        hh.removeCallbacks(chk);
        hh.removeCallbacks(expire);
        if (bootThread != null) bootThread.interrupt();
        cleanupAudio();
        awakeUntil = 0;
        Reader.eye(Reader.IDLE);
        super.onDestroy();
    }
}






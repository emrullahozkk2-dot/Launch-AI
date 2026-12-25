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
import org.vosk.android.SpeechService;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.security.MessageDigest;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Internetsiz Türkçe ses tanıma ile "Hey Cudi" bekleyen sürekli servis. */
public class VoiceService extends Service implements RecognitionListener {
    static final String MODEL_NAME = "vosk-model-small-tr-0.3";
    static final String MODEL_URL = "https://alphacephei.com/vosk/models/" + MODEL_NAME + ".zip";
    static final String MODEL_SHA256 = "8c8d07cec1bce31add14967c16891c84152cdf76d391e33c08278119b9ea96e5";
    static final long SESSION_MS = 10 * 60 * 1000L;
    static VoiceService instance;
    private volatile boolean paused;
    private final Runnable expire = () -> {
        if (!paused && !isAwake()) {
            Reader.resetConversation();
            Reader.eye(Reader.IDLE);
            Reader.caption("Sohbet beklemede. Hey Asistan de.");
        }
    };

    Model model;
    SpeechService speech;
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
        getSharedPreferences("launchai", MODE_PRIVATE).edit().putString("voice_status", text).apply();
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
            report("Türkçe ses modeli kontrol ediliyor...");
            if (!repair && VoiceModelStore.looksComplete(md)) {
                try {
                    opened = new Model(md.getAbsolutePath());
                } catch (Exception cachedError) {
                    report("Önceki ses modeli açılamadı. APK içindeki model yeniden kuruluyor...");
                }
            }
            if (opened == null) {
                ensureRunning();
                phase = "model kurulumu / onarım";
                if (dir.getUsableSpace() > 0 && dir.getUsableSpace() < 150L * 1024 * 1024)
                    throw new IOException("Ses modelini onarmak için en az 150 MB boş alan gerekli.");
                installModel(dir);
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
                speech = new SpeechService(r, 16000.0f);
                if (!speech.startListening(this)) throw new IOException("Mikrofon dinlemesi başlatılamadı.");
            }
            Reader.eye(Reader.IDLE);
            report("Asistan hazır. Hey Asistan de.");
        } catch (Exception | LinkageError e) {
            if (opened != null) opened.close();
            cleanupAudio();
            started = false;
            if (!destroyed && instance == this) {
                Reader.eye(Reader.ERR);
                String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                report("Ses hatası (" + phase + "): " + detail +
                    ". Ses modelini onar seçeneğini dene.");
            }
        }
    }

    void installModel(File dir) throws Exception {
        File zip = File.createTempFile("cudi-model-", ".part", dir);
        File tmp = File.createTempFile("cudi-extract-", ".tmp", dir);
        if (!tmp.delete() || !tmp.mkdirs()) {
            zip.delete();
            throw new IOException("Geçici model klasörü oluşturulamadı.");
        }
        HttpURLConnection c = null;
        try {
            InputStream bundled = null;
            try {
                bundled = getAssets().open("vosk/" + MODEL_NAME + ".zip");
            } catch (FileNotFoundException missing) {
                // Source-only developer builds may omit the bundled asset.
            }
            long total;
            InputStream source;
            if (bundled != null) {
                report("APK içindeki Türkçe ses modeli hazırlanıyor (internet gerekmez)...");
                total = 36855784L;
                source = bundled;
            } else {
                report("Türkçe ses modeli resmi sunucudan indiriliyor...");
                c = (HttpURLConnection) new URL(MODEL_URL).openConnection();
                c.setConnectTimeout(20000);
                c.setReadTimeout(60000);
                c.setInstanceFollowRedirects(true);
                if (c.getResponseCode() != HttpURLConnection.HTTP_OK)
                    throw new IOException("Model indirme HTTP " + c.getResponseCode());
                total = c.getContentLengthLong();
                source = c.getInputStream();
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            long got = 0;
            int last = -1;
            try (InputStream in = source; FileOutputStream out = new FileOutputStream(zip)) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    ensureRunning();
                    if (n == 0) continue;
                    got += n;
                    if (got > 100L * 1024 * 1024) throw new IOException("Model dosyası beklenenden büyük.");
                    out.write(buf, 0, n);
                    digest.update(buf, 0, n);
                    if (total > 0) {
                        int pct = (int) (got * 100 / total);
                        if (pct / 10 != last) {
                            last = pct / 10;
                            report("Türkçe ses modeli hazırlanıyor %" + Math.min(pct, 100));
                        }
                    }
                }
            }
            if (got != 36855784L || (total > 0 && got != total))
                throw new IOException("Model dosyası eksik.");
            StringBuilder hex = new StringBuilder();
            for (byte x : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", x & 0xff));
            if (!MODEL_SHA256.equals(hex.toString()))
                throw new IOException("Model SHA-256 doğrulaması başarısız.");
            ensureRunning();
            report("Model arşivi doğrulanıyor ve açılıyor...");
            VoiceModelStore.extract(zip, tmp, this::ensureRunning);

            File extracted = new File(tmp, MODEL_NAME);
            if (!VoiceModelStore.looksComplete(extracted))
                throw new IOException("Türkçe model arşivinde gerekli dosyalar eksik.");
            synchronized (this) {
                ensureRunning();
                VoiceModelStore.install(extracted, new File(dir, MODEL_NAME));
            }
        } finally {
            if (c != null) c.disconnect();
            zip.delete();
            VoiceModelStore.deleteTree(tmp);
        }
    }

    private synchronized void cleanupAudio() {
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

    void handle(String text) {
        if (paused) return;
        String rest = VoiceCommands.afterWake(text);
        if (rest == null && !isAwake()) return;
        if (Reader.instance == null) {
            Toast.makeText(this, "Erişilebilirlik servisini aç.", Toast.LENGTH_LONG).show();
            return;
        }
        String command = rest == null ? text : rest;
        if (VoiceCommands.sleepCommand(command)) {
            sleep();
            pause(true);
            Reader.command("sohbeti bitir");
            return;
        }
        if (!isAwake()) Reader.resetConversation();
        activate();
        Reader.caption("Duydum: " + command);
        Reader.eye(Reader.LISTEN);
        pause(true);
        if (command.trim().isEmpty()) {
            Reader.say("Buyur, seni dinliyorum.");
        } else {
            Reader.command(command);
        }
    }

    @Override
    public void onPartialResult(String h) {
        try {
            String t = norm(new JSONObject(h).optString("partial"));
            if (!paused && !t.isEmpty() && (isAwake() || VoiceCommands.afterWake(t) != null))
                Reader.eye(Reader.LISTEN);
        } catch (Exception ignored) {}
    }

    @Override
    public void onResult(String h) {
        try {
            String t = norm(new JSONObject(h).optString("text"));
            if (!t.isEmpty()) handle(t);
        } catch (Exception ignored) {}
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

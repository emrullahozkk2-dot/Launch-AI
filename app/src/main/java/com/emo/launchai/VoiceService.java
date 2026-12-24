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
    boolean started;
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
        startFg("Cudi hazırlanıyor...");
        if (!started) {
            started = true;
            new Thread(this::boot).start();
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

    void boot() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cudi:voice");
            wakeLock.acquire();

            File dir = new File(getFilesDir(), "vosk");
            dir.mkdirs();
            File md = new File(dir, MODEL_NAME);
            if (!new File(md, "am").isDirectory()) {
                Reader.eye(Reader.LOAD);
                download(dir);
            }
            Reader.eye(Reader.LOAD);
            Reader.caption("Ses modeli yükleniyor...");
            model = new Model(md.getAbsolutePath());
            Recognizer r = new Recognizer(model, 16000.0f);
            speech = new SpeechService(r, 16000.0f);
            speech.startListening(this);
            Reader.eye(Reader.IDLE);
            Reader.caption("Asistan dinlemede. \"Hey Asistan\" de.");
            startFg("Cudi dinliyor");
        } catch (Exception e) {
            started = false;
            Reader.eye(Reader.ERR);
            Reader.caption("Ses hatası: " + e.getMessage());
        }
    }

    void download(File dir) throws Exception {
        File zip = new File(dir, "model.zip");
        HttpURLConnection c = (HttpURLConnection) new URL(MODEL_URL).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        long total = c.getContentLengthLong();
        byte[] buf = new byte[65536];
        int n;
        long got = 0;
        int last = -1;
        InputStream in = c.getInputStream();
        FileOutputStream out = new FileOutputStream(zip);
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            got += n;
            if (total > 0) {
                int pct = (int) (got * 100 / total);
                if (pct != last && pct % 5 == 0) {
                    last = pct;
                    Reader.caption("Türkçe ses modeli indiriliyor %" + pct);
                }
            }
        }
        out.close();
        in.close();

        Reader.caption("Ses modeli açılıyor...");
        File tmp = new File(dir, "tmp");
        deleteRec(tmp);
        tmp.mkdirs();
        String base = tmp.getCanonicalPath() + File.separator;
        ZipInputStream zi = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)));
        ZipEntry e;
        while ((e = zi.getNextEntry()) != null) {
            File f = new File(tmp, e.getName());
            if (!f.getCanonicalPath().startsWith(base)) throw new IOException("Geçersiz zip");
            if (e.isDirectory()) {
                f.mkdirs();
                continue;
            }
            f.getParentFile().mkdirs();
            FileOutputStream fo = new FileOutputStream(f);
            while ((n = zi.read(buf)) > 0) fo.write(buf, 0, n);
            fo.close();
        }
        zi.close();
        zip.delete();
        File extracted = new File(tmp, MODEL_NAME);
        if (!extracted.isDirectory()) throw new IOException("Model klasörü bulunamadı");
        if (!extracted.renameTo(new File(dir, MODEL_NAME))) throw new IOException("Model taşınamadı");
        deleteRec(tmp);
    }

    static void deleteRec(File f) {
        if (!f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRec(k);
        f.delete();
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
        Reader.caption("Mikrofon hatası: " + e.getMessage());
    }

    @Override
    public void onTimeout() {
    }

    @Override
    public void onDestroy() {
        instance = null;
        hh.removeCallbacks(chk);
        hh.removeCallbacks(expire);
        if (speech != null) {
            speech.stop();
            speech.shutdown();
        }
        if (model != null) model.close();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        Reader.eye(Reader.IDLE);
        super.onDestroy();
    }
}

package com.emo.launchai;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** GitHub "latest" sürümünden otomatik güncelleme. */
public class Updater {
    static final String API = "https://api.github.com/repos/emrullahozkk2-dot/Launch-AI/releases/tags/latest";
    static volatile long armedUntil = 0;
    static volatile long lastActivity = 0;
    static volatile boolean busy = false;
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    static long currentVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (Exception e) {
            return 0;
        }
    }

    static void note(final Context ctx, boolean show, final String msg) {
        if (!show) return;
        Reader.caption(msg);
        MAIN.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show());
    }

    /** force=true: kullanıcı istedi, hemen indir ve kur. false: sessiz arka plan kontrolü. */
    static void check(final Context ctx, final boolean force) {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                int code = c.getResponseCode();
                if (code != 200) {
                    note(ctx, force, "Güncelleme bilgisi alınamadı (" + code + ").");
                    return;
                }
                JSONObject j = new JSONObject(Reader.readAll(c.getInputStream()));
                Matcher m = Pattern.compile("versionCode=(\\d+)").matcher(j.optString("body"));
                if (!m.find()) return;
                long remote = Long.parseLong(m.group(1));
                if (remote <= currentVersion(ctx)) {
                    note(ctx, force, "Zaten güncel (sürüm " + remote + ").");
                    return;
                }
                String url = null;
                JSONArray assets = j.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url");
                    }
                }
                if (url == null) return;
                if (!force && System.currentTimeMillis() - lastActivity < 10 * 60 * 1000L) return; // komut kullanılıyor, bekle
                note(ctx, true, "Yeni sürüm " + remote + " indiriliyor...");
                File apk = new File(ctx.getCacheDir(), "update.apk");
                download(url, apk);
                install(ctx, apk);
            } catch (Exception e) {
                note(ctx, force, "Güncelleme hatası: " + e.getMessage());
            } finally {
                busy = false;
            }
        }).start();
    }

    static void download(String url, File dest) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        InputStream in = c.getInputStream();
        FileOutputStream out = new FileOutputStream(dest);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.close();
        in.close();
    }

    static void install(Context ctx, File apk) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int id = pi.createSession(sp);
        PackageInstaller.Session s = pi.openSession(id);
        InputStream in = new FileInputStream(apk);
        OutputStream out = s.openWrite("launchai", 0, apk.length());
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        s.fsync(out);
        out.close();
        in.close();
        Intent i = new Intent(ctx, InstallReceiver.class);
        i.setAction("com.emo.launchai.INSTALL_RESULT");
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent pend = PendingIntent.getBroadcast(ctx, id, i, fl);
        armedUntil = System.currentTimeMillis() + 3 * 60 * 1000L;
        s.commit(pend.getIntentSender());
        s.close();
    }
}

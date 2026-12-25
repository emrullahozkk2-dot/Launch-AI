package com.emo.launchai;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;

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
    static final String RELEASE_API = "https://api.github.com/repos/emrullahozkk2-dot/Launch-AI/releases";
    static final String DOWNLOAD_BASE = "https://github.com/emrullahozkk2-dot/Launch-AI/releases/download/";
    static final String[] UPDATE_ENDPOINTS = { RELEASE_API + "/latest", RELEASE_API + "/tags/latest" };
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

    static final class Release {
        final long version, size;
        final String url, digest;
        Release(long v, long bytes, String address, String hash) {
            version = v; size = bytes; url = address; digest = hash;
        }
    }

    static Release readRelease(String endpoint) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "LaunchAI-Android-Updater");
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            int status = conn.getResponseCode();
            if (status != 200) throw new IOException("Yayın bilgisi HTTP " + status);
            JSONObject json = new JSONObject(Reader.readAll(conn.getInputStream()));
            Matcher version = Pattern.compile("versionCode=(\\d+)").matcher(json.optString("body"));
            if (!version.find()) throw new IOException("Yayın sürüm numarası eksik.");
            long v = Long.parseLong(version.group(1));
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    if (!"launch-ai.apk".equals(asset.optString("name"))) continue;
                    String url = asset.optString("browser_download_url");
                    long size = asset.optLong("size", -1);
                    if (!url.startsWith(DOWNLOAD_BASE) || size <= 0 ||
                        !"uploaded".equals(asset.optString("state", "uploaded"))) continue;
                    String digest = asset.optString("digest", "");
                    if (!digest.matches("sha256:[0-9a-fA-F]{64}")) {
                        Matcher hash = Pattern.compile("sha256=([0-9a-fA-F]{64})").matcher(json.optString("body"));
                        if (!hash.find()) continue;
                        digest = "sha256:" + hash.group(1);
                    }
                    return new Release(v, size, url, digest);
                }
            }
            throw new IOException("Yayında kurulabilir APK bulunamadı.");
        } finally {
            conn.disconnect();
        }
    }

    static Release findRelease() throws Exception {
        Exception last = null;
        for (int round = 0; round < 2; round++) {
            for (String endpoint : UPDATE_ENDPOINTS) {
                try { return readRelease(endpoint); }
                catch (Exception e) { last = e; }
            }
            if (round == 0) Thread.sleep(2500);
        }
        throw new IOException(last == null ? "Güncelleme bilgisi alınamadı." : last.getMessage());
    }

    /** force=true: kullanıcı istedi; false: arka plan kontrolü. */
    static synchronized void check(final Context ctx, final boolean force) {
        if (busy) {
            note(ctx, force, "Güncelleme kontrolü zaten devam ediyor.");
            return;
        }
        busy = true;
        new Thread(() -> {
            File apk = new File(ctx.getCacheDir(), "update-partial.apk");
            try {
                Release release = findRelease();
                if (release.version <= currentVersion(ctx)) {
                    note(ctx, force, "Zaten güncel (sürüm " + release.version + ").");
                    return;
                }
                if (!force && System.currentTimeMillis() - lastActivity < 10 * 60 * 1000L) return;
                note(ctx, true, "Yeni sürüm " + release.version + " indiriliyor...");
                try {
                    download(release, apk);
                } catch (IOException first) {
                    // A release can be changing while the user is downloading.
                    Thread.sleep(2500);
                    release = findRelease();
                    if (release.version <= currentVersion(ctx)) return;
                    download(release, apk);
                }
                verifyApk(ctx, apk, release.version);
                note(ctx, true, "İmza doğrulandı. Android kurulum onayı bekleniyor.");
                install(ctx, apk);
            } catch (Exception e) {
                note(ctx, force, "Güncelleme hatası: " + e.getMessage()
                    + ". GitHub yayın sayfasından APK'yı elle de kurabilirsin.");
            } finally {
                apk.delete();
                busy = false;
            }
        }, "launch-update").start();
    }

    static void download(Release release, File dest) throws Exception {
        if (release.size > 200L * 1024 * 1024) throw new IOException("APK boyutu çok büyük.");
        HttpURLConnection c = (HttpURLConnection) new URL(release.url).openConnection();
        try {
            c.setRequestProperty("User-Agent", "LaunchAI-Android-Updater");
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("APK indirme HTTP " + code);
            if (!"https".equals(c.getURL().getProtocol())) throw new IOException("Güvensiz indirme adresi.");
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            long got = 0;
            byte[] buf = new byte[65536];
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(dest)) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    got += n;
                    if (got > release.size) throw new IOException("APK boyutu uyuşmuyor.");
                    out.write(buf, 0, n);
                    hash.update(buf, 0, n);
                }
            }
            if (got != release.size) throw new IOException("APK indirmesi tamamlanmadı.");
            if (!release.digest.matches("sha256:[0-9a-fA-F]{64}")) throw new IOException("U55-D01: Yayın özeti eksik.");
            {
                StringBuilder hex = new StringBuilder();
                for (byte b : hash.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
                if (!release.digest.substring(7).equalsIgnoreCase(hex.toString()))
                    throw new IOException("APK bütünlük kontrolü başarısız.");
            }
        } finally {
            c.disconnect();
        }
    }

    static void verifyApk(Context ctx, File apk, long version) throws Exception {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo downloaded = pm.getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        PackageInfo installed = pm.getPackageInfo(ctx.getPackageName(), 0);
        if (downloaded == null || !ctx.getPackageName().equals(downloaded.packageName) ||
                downloaded.getLongVersionCode() != version || version <= installed.getLongVersionCode())
            throw new IOException("U55-P01: APK uygulama kimliği veya sürümü uyuşmuyor.");

        // Do not rely on the OEM PackageManager archive signingInfo field:
        // it can be null on a valid V2 signed APK. Verify the complete signed APK
        // using Android's official cryptographic verifier and the pinned certificate.
        try {
            ReleaseSignature.verify(apk);
        } catch (LinkageError unavailable) {
            // Some OEM Java runtimes may not implement a host-verifier class.
            // Accept only if the Android archive verifier returns the pinned signer.
            PackageInfo archive = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
            Signature[] available = archive == null || archive.signingInfo == null ? null : archive.signingInfo.getApkContentsSigners();
            if (available == null || available.length == 0) {
                archive = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNATURES);
                available = archive == null ? null : archive.signatures;
            }
            if (available == null || available.length != 1 || !ReleaseSignature.trusted(available[0].toByteArray()))
                throw new IOException("U55-S04: Bu cihazda resmi APK imzası doğrulanamadı.", unavailable);
        }

        // A readable installed signer must match; on devices unable to expose it,
        // PackageInstaller still enforces the installed package's signing identity.
        Signature[] installedSigners = null;
        try {
            PackageInfo info = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (info.signingInfo != null) installedSigners = info.signingInfo.getApkContentsSigners();
        } catch (RuntimeException ignored) {}
        if (installedSigners == null || installedSigners.length == 0) {
            try {
                PackageInfo info = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_SIGNATURES);
                installedSigners = info.signatures;
            } catch (RuntimeException ignored) {}
        }
        if (installedSigners != null && installedSigners.length > 0 &&
                (installedSigners.length != 1 || !ReleaseSignature.trusted(installedSigners[0].toByteArray())))
            throw new IOException("U55-S03: Kurulu uygulama farklı bir sertifika kullanıyor.");
    }

    static void install(Context ctx, File apk) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(ctx.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
        int id = pi.createSession(sp);
        boolean committed = false;
        try (PackageInstaller.Session session = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                session.fsync(out);
            }
            Intent i = new Intent(ctx, InstallReceiver.class);
            i.setAction("com.emo.launchai.INSTALL_RESULT");
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pend = PendingIntent.getBroadcast(ctx, id, i, fl);
            // Keep the OS installation confirmation visible; never click it on the user's behalf.
            armedUntil = 0;
            session.commit(pend.getIntentSender());
            committed = true;
        } finally {
            if (!committed) try { pi.abandonSession(id); } catch (Exception ignored) {}
        }
    }
}

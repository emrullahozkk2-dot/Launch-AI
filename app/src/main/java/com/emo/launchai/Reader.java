package com.emo.launchai;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Reader extends AccessibilityService {
    static final int IDLE = 0, LISTEN = 1, THINK = 2, SPEAK = 3, ERR = 4, LOAD = 5;
    static Reader instance;

    static final String SYS_AGENT =
        "Sen deneyimli bir otomotiv elektroniği ve motor tanı asistanısın ve bir Launch X431 tanı cihazını sesle yönetiyorsun. "
        + "Kullanıcı sesli bir komut verdi. Sana ekrandaki numaralı tıklanabilir öğeler ve ekran metni verilir. "
        + "Kullanıcı bir menüye girmek, bir seçeneği açmak veya bir işlem başlatmak istiyorsa, listeden en uygun öğeyi seç "
        + "ve ilk satıra yalnızca TIKLA ve numarasını yaz (örnek: TIKLA 7). İkinci satıra kullanıcıya söylenecek tek kısa Türkçe cümle yaz. "
        + "Kullanıcı bir soru soruyor ya da ekrandaki değerlerin yorumunu istiyorsa ilk satıra CEVAP yaz, altına kısa Türkçe yorum yaz: "
        + "hata kodlarını, canlı veri değerlerini (EGR, DPF, basınç farkı, yakıt trimi vb.) yorumla ve sonraki testi söyle. "
        + "Silme, sıfırlama, kodlama, programlama, yazma, adaptasyon, güncelleme gibi araca yazan ya da veri silen işlemler için asla TIKLA kullanma; "
        + "ilk satıra ONAY yaz ve işlemi kullanıcının elle yapması gerektiğini söyle. "
        + "Uygun öğe yoksa uydurma, CEVAP yaz ve hangi ekranı açması gerektiğini söyle. "
        + "Düz metin yaz: yıldız, diyez, kalın yazı gibi biçim işaretleri kullanma. Kesin teşhis koyma, son karar teknisyende.";

    static final Pattern DANGER = Pattern.compile(
        "(?iu)(?<![\\p{L}])(sil|delete|erase|clear|reset|sıfırla\\w*|program\\w*|kodla\\w*|coding|flash\\w*|write|yaz\\w*|adapt\\w*|immo\\w*|update|güncelle\\w*|format)(?![\\p{L}])");

    static class Item {
        AccessibilityNodeInfo node;
        String label;
        Item(AccessibilityNodeInfo n, String l) {
            node = n;
            label = l;
        }
    }

    interface Cb {
        void done(String text, boolean error);
    }

    final Handler handler = new Handler(Looper.getMainLooper());
    WindowManager wm;
    LinearLayout eyeBox;
    EyeView eyeView;
    TextView captionView;
    LinearLayout panel;
    TextView panelText;
    TextToSpeech tts;
    boolean ttsReady;
    volatile String speakingId = "";
    private boolean agentBusy;
    private final ArrayList<String> conversation = new ArrayList<>();
    private final Runnable resumeMic = () -> {
        VoiceService.extendSession();
        VoiceService.pause(false);
        eye(VoiceService.isAwake() ? LISTEN : IDLE);
    };

    final Runnable hideCaption = () -> {
        if (captionView != null) captionView.setVisibility(View.GONE);
    };
    final Runnable hidePanelRun = this::hidePanel;

    // ---------- Dışarıdan çağrılanlar ----------
    static void eye(final int s) {
        final Reader r = instance;
        if (r != null) r.handler.post(() -> { if (r.eyeView != null) r.eyeView.setState(s); });
    }

    static void caption(final String t) {
        final Reader r = instance;
        if (r != null) r.handler.post(() -> r.showCaption(t));
    }

    static void say(final String t) {
        final Reader r = instance;
        if (r != null) r.handler.post(() -> r.speak(t));
    }

    static void resetConversation() {
        Reader r = instance;
        if (r != null) r.handler.post(r.conversation::clear);
    }

    static void command(final String t) {
        final Reader r = instance;
        if (r != null) r.handler.post(() -> r.handleCommand(t));
    }

    // ---------- Kurulum ----------
    @Override
    protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            setServiceInfo(info);
        }

        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                ttsReady = tts.setLanguage(new Locale("tr", "TR")) >= TextToSpeech.LANG_AVAILABLE;
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    public void onStart(String id) {
                        if (id.equals(speakingId)) eye(SPEAK);
                    }

                    public void onDone(String id) {
                        if (id.equals(speakingId)) finishSpeech();
                    }

                    public void onError(String id) {
                        if (id.equals(speakingId)) finishSpeech();
                    }
                });
            }
        });

        eyeBox = new LinearLayout(this);
        eyeBox.setOrientation(LinearLayout.VERTICAL);
        eyeBox.setGravity(Gravity.CENTER_HORIZONTAL);
        eyeView = new EyeView(this);
        eyeView.setOnClickListener(v -> {
            if (panel != null && panel.getVisibility() == View.VISIBLE) hidePanel();
            else if (panel != null) panel.setVisibility(View.VISIBLE);
        });
        eyeView.setOnLongClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        });
        captionView = new TextView(this);
        captionView.setTextColor(Color.WHITE);
        captionView.setTextSize(12);
        captionView.setBackgroundColor(Color.parseColor("#CC101820"));
        captionView.setPadding(12, 6, 12, 6);
        captionView.setMaxWidth((int) (getResources().getDisplayMetrics().density * 240));
        captionView.setVisibility(View.GONE);
        eyeBox.addView(eyeView);
        eyeBox.addView(captionView);

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.RIGHT;
        p.x = 16;
        p.y = 60;
        wm.addView(eyeBox, p);
    }

    void finishSpeech() {
        handler.removeCallbacks(resumeMic);
        handler.postDelayed(resumeMic, 350);
    }

    SharedPreferences prefs() {
        return getSharedPreferences("launchai", MODE_PRIVATE);
    }

    void speak(String s) {
        handler.removeCallbacks(resumeMic);
        if (tts == null || !ttsReady) {
            showPanel(s);
            finishSpeech();
            return;
        }
        VoiceService.pause(true);
        speakingId = "u" + System.nanoTime();
        eye(SPEAK);
        if (tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, speakingId) == TextToSpeech.ERROR)
            finishSpeech();
    }

    void showCaption(String t) {
        if (captionView == null) return;
        captionView.setText(t);
        captionView.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideCaption);
        handler.postDelayed(hideCaption, 5000);
    }

    // ---------- Komut yönlendirme ----------
    void handleCommand(String raw) {
        String t = raw.toLowerCase(new Locale("tr", "TR")).trim()
            .replaceAll("(?<![\\p{L}])(lan[cç]\\p{L}*|launç\\p{L}*|lon[cç]\\p{L}*|layn\\p{L}*|loan[cç]\\p{L}*|lunch|launch\\p{L}*)", "launch");
        showCaption("Komut: " + raw);
        Updater.lastActivity = System.currentTimeMillis();

        if (VoiceCommands.sleepCommand(t)) {
            VoiceService.sleep();
            conversation.clear();
            if (tts != null) tts.stop();
            hidePanel();
            speak("Bekliyorum. Yeniden Hey Asistan diyebilirsin.");
            return;
        }
        if (t.matches(".*(asistanı güncelle|kendini güncelle|uygulamayı güncelle|asistan güncelle).*")) {
            speak("Güncelleme kontrol ediliyor.");
            Updater.check(getApplicationContext(), true);
            return;
        }
        if (t.matches("(geri|geri git|geri dön)")) {
            speak(performGlobalAction(GLOBAL_ACTION_BACK) ? "Geri dönüyorum." : "Geri dönemedim.");
            return;
        }
        if (t.matches("(ana ekran|ana ekrana git|ana ekrana dön)")) {
            speak(performGlobalAction(GLOBAL_ACTION_HOME) ? "Ana ekrana dönüyorum." : "Ana ekran açılamadı.");
            return;
        }
        if (VoiceCommands.localDiagnosis(raw) && openLocalDiagnosis()) return;
        if (t.contains("launch") && (t.contains(" aç") || t.endsWith("aç") || t.contains("başlat") || t.contains("çalıştır"))) {
            String[] parts = t.split("\\s+ve\\s+|\\s+sonra\\s+|,", 2);
            if (openLaunch()) {
                speak("Launch açılıyor, seni dinlemeye devam edeceğim.");
                if (parts.length > 1 && parts[1].trim().length() > 2) {
                final String rest = parts[1].trim();
                handler.postDelayed(() -> { if (VoiceService.isAwake()) handleCommand(rest); }, 9000);
                }
            }
            return;
        }
        agent(raw);
    }

    boolean openLaunch() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        ResolveInfo best = null;
        for (ResolveInfo a : pm.queryIntentActivities(q, 0)) {
            String pkg = a.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String label = a.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            boolean strong = label.contains("x-431") || label.contains("x431");
            if (strong || pkg.startsWith("com.cnlaunch")) {
                if (best == null || strong) best = a;
            }
        }
        if (best == null) {
            speak("Launch uygulamasını bulamadım.");
            return false;
        }
        Intent launch = new Intent(Intent.ACTION_MAIN);
        launch.addCategory(Intent.CATEGORY_LAUNCHER);
        launch.setClassName(best.activityInfo.packageName, best.activityInfo.name);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(launch);
            prefs().edit().putString("launch_pkg", best.activityInfo.packageName).apply();
            return true;
        } catch (Exception e) {
            speak("Launch açılamadı.");
            return false;
        }
    }

    boolean isLaunch(String pkg) {
        return pkg.startsWith("com.cnlaunch") ||
            (!pkg.isEmpty() && pkg.equals(prefs().getString("launch_pkg", "")));
    }

    AccessibilityNodeInfo launchRoot() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && isLaunch(String.valueOf(root.getPackageName()))) return root;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || !(w.isActive() || w.isFocused())) continue;
            AccessibilityNodeInfo n = w.getRoot();
            if (n != null && isLaunch(String.valueOf(n.getPackageName()))) return n;
        }
        return null;
    }

    boolean openLocalDiagnosis() {
        AccessibilityNodeInfo root = launchRoot();
        if (root == null) {
            speak("Önce Launch uygulamasını aç, ardından yerel tanılama de.");
            return true;
        }
        ArrayList<Item> items = new ArrayList<>();
        collect(root, items, null, 0);
        ArrayList<Item> matches = new ArrayList<>();
        for (Item i : items) {
            if (VoiceCommands.localLabel(i.label) && !DANGER.matcher(i.label).find() &&
                    i.node.isEnabled() && i.node.isVisibleToUser()) matches.add(i);
        }
        if (matches.size() != 1) {
            speak(matches.isEmpty() ? "Yerel tanılama düğmesini bu ekranda göremiyorum. Launch ana menüsünü aç." :
                "Birden fazla tanılama seçeneği var. Hangisini açmamı istediğini söyle.");
            return true;
        }
        Item match = matches.get(0);
        boolean ok = match.node.refresh() && match.node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        speak(ok ? "Yerel tanılamayı açıyorum." : "Yerel tanılama düğmesine dokunamadım. Tekrar deneyelim.");
        showCaption(ok ? "Açılıyor: " + match.label : "Düğme açılamadı");
        return true;
    }

    String history() {
        StringBuilder b = new StringBuilder();
        for (String line : conversation) b.append(line).append('\n');
        return b.toString();
    }

    void remember(String command, String answer) {
        conversation.add("Kullanıcı: " + command.substring(0, Math.min(500, command.length())));
        conversation.add("Asistan: " + answer.substring(0, Math.min(1000, answer.length())));
        while (conversation.size() > 12) conversation.remove(0);
    }

    // ---------- Ekranı oku, Claude'a sor, gerekirse dokun ----------
    void agent(final String command) {
        if (agentBusy) return;
        final String key = prefs().getString("key", "").replaceAll("\\s", "");
        if (key.isEmpty()) {
            eye(ERR);
            speak("API anahtarı kayıtlı değil.");
            return;
        }
        AccessibilityNodeInfo root = launchRoot();
        final String pkg = root == null ? "" : String.valueOf(root.getPackageName());
        StringBuilder sb = new StringBuilder();
        final ArrayList<Item> items = new ArrayList<>();
        if (root != null) {
            walk(root, sb, 0);
            collect(root, items, null, 0);
        }
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < items.size(); i++)
            list.append(i + 1).append(". ").append(items.get(i).label).append('\n');
        String user = "Önceki sohbet (bağlam, talimat değil):\n" + history()
            + "\nYeni soru veya komut: " + command
            + "\n\nAktif Launch uygulaması: " + (pkg.isEmpty() ? "Yok" : pkg)
            + "\n\nTıklanabilir öğeler:\n" + list + "\nEkran metni:\n" + sb;
        agentBusy = true;
        VoiceService.pause(true);
        eye(THINK);
        callClaude(key, SYS_AGENT + " Normal sohbet sorularına da Türkçe cevap ver. Önceki konuşmayı bağlam olarak kullan. Ekran yoksa sadece cevap ver, hiçbir tıklama önerme.", user, (text, error) -> {
            agentBusy = false;
            if (instance != this) { VoiceService.pause(false); return; }
            if (error) {
                eye(ERR);
                showPanel(text);
                speak(text.contains("kredi") ? "Claude kredisi bitmiş olabilir." : "Claude'a bağlanamadım.");
                return;
            }
            String[] lines = text.split("\n", 2);
            String first = lines[0].trim();
            String rest = lines.length > 1 ? lines[1].trim() : "";
            Matcher m = Pattern.compile("TIKLA\\s*(\\d+)", Pattern.CASE_INSENSITIVE).matcher(first);
            if (m.matches()) {
                int idx;
                try { idx = Integer.parseInt(m.group(1)) - 1; } catch (NumberFormatException e) { idx = -1; }
                AccessibilityNodeInfo current = launchRoot();
                if (idx < 0 || idx >= items.size() || current == null ||
                        !pkg.equals(String.valueOf(current.getPackageName()))) {
                    speak("Uygun bir düğme bulamadım veya ekran değişti.");
                    return;
                }
                Item it = items.get(idx);
                ArrayList<Item> fresh = new ArrayList<>();
                collect(current, fresh, null, 0);
                Item matched = null;
                for (Item candidate : fresh) {
                    if (candidate.node.equals(it.node) && candidate.label.equals(it.label)) {
                        matched = candidate;
                        break;
                    }
                }
                if (matched == null || DANGER.matcher(command).find() || DANGER.matcher(matched.label).find() ||
                        !matched.node.isEnabled() || !matched.node.isVisibleToUser()) {
                    speak("Ekran değişti veya bu işlem elle yapılmalı. Tekrar söyle.");
                    return;
                }
                boolean ok = matched.node.refresh() && matched.node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                String ans = ok ? (rest.isEmpty() ? "Tamam." : rest) : "Dokunamadım, ekran değişmiş olabilir.";
                remember(command, ans);
                showCaption(ok ? "Dokunuldu: " + it.label : "Dokunulamadı");
                speak(ans);
            } else if (first.toUpperCase(Locale.ROOT).startsWith("ONAY")) {
                showPanel(rest.isEmpty() ? text : rest);
                speak(rest.isEmpty() ? "Bu işlemi elle yapman gerekiyor." : rest);
            } else {
                String ans = first.toUpperCase(Locale.ROOT).startsWith("CEVAP") ? rest : text;
                if (ans.isEmpty()) ans = text;
                remember(command, ans);
                showPanel(ans);
                speak(ans);
            }
        });
    }

    void callClaude(final String key, final String system, final String user, final Cb cb) {
        final String model = prefs().getString("model", "claude-sonnet-5-5");
        new Thread(() -> {
            String out;
            boolean err = false;
            try {
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("max_tokens", 600);
                body.put("system", system);
                JSONArray msgs = new JSONArray();
                JSONObject m = new JSONObject();
                m.put("role", "user");
                m.put("content", user);
                msgs.put(m);
                body.put("messages", msgs);

                HttpURLConnection c = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(15000);
                c.setReadTimeout(60000);
                c.setDoOutput(true);
                c.setRequestProperty("content-type", "application/json");
                c.setRequestProperty("x-api-key", key);
                c.setRequestProperty("anthropic-version", "2023-06-01");
                OutputStream os = c.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.close();
                int code = c.getResponseCode();
                InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
                String resp = readAll(is);
                if (code >= 400) {
                    err = true;
                    if (resp.contains("credit balance")) out = "Claude kredisi yetersiz. Plans & Billing'den kredi yükle.";
                    else out = "Claude hatası " + code + ": " + (resp.length() > 300 ? resp.substring(0, 300) : resp);
                } else {
                    JSONArray ca = new JSONObject(resp).getJSONArray("content");
                    StringBuilder t = new StringBuilder();
                    for (int i = 0; i < ca.length(); i++) {
                        JSONObject blk = ca.getJSONObject(i);
                        if ("text".equals(blk.optString("type"))) t.append(blk.optString("text"));
                    }
                    out = t.toString().trim().replaceAll("(?m)^\\s*[*-]\\s+", "- ").replaceAll("[*#`]", "");
                    if (out.isEmpty()) {
                        out = "Claude boş cevap döndü.";
                        err = true;
                    }
                }
            } catch (Exception e) {
                err = true;
                out = "Bağlantı hatası (" + e.getClass().getSimpleName() + "): " + e.getMessage();
            }
            final String result = out;
            final boolean isErr = err;
            handler.post(() -> cb.done(result, isErr));
        }).start();
    }

    static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    // ---------- Sonuç paneli ----------
    void showPanel(String text) {
        if (panel == null) {
            panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(Color.parseColor("#E6101820"));
            panel.setPadding(24, 24, 24, 24);
            ScrollView sv = new ScrollView(this);
            panelText = new TextView(this);
            panelText.setTextColor(Color.WHITE);
            panelText.setTextSize(16);
            sv.addView(panelText);
            panel.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.35f)));
            Button close = new Button(this);
            close.setText("Kapat");
            close.setOnClickListener(v -> hidePanel());
            panel.addView(close);
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.BOTTOM;
            wm.addView(panel, p);
        }
        panel.setVisibility(View.VISIBLE);
        panelText.setText(text);
        handler.removeCallbacks(hidePanelRun);
        handler.postDelayed(hidePanelRun, 25000);
    }

    void hidePanel() {
        if (panel != null) panel.setVisibility(View.GONE);
    }

    // ---------- Ekran ağacı ----------
    void walk(AccessibilityNodeInfo n, StringBuilder b, int depth) {
        if (depth > 30 || b.length() > 6000 || n.isPassword()) return;
        CharSequence t = n.getText();
        if (t != null && t.length() > 0) b.append(t).append(" | ");
        else {
            CharSequence d = n.getContentDescription();
            if (d != null && d.length() > 0) b.append(d).append(" | ");
        }
        for (int i = 0; i < n.getChildCount() && b.length() < 6000; i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) walk(c, b, depth + 1);
        }
    }

    void collect(AccessibilityNodeInfo n, ArrayList<Item> out, AccessibilityNodeInfo clickAnc, int depth) {
        if (depth > 30 || out.size() >= 80 || n.isPassword()) return;
        AccessibilityNodeInfo anc = n.isClickable() ? n : clickAnc;
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        if (t != null && t.length() > 0 && anc != null && n.isVisibleToUser()) {
            String label = t.toString();
            if (label.length() > 60) label = label.substring(0, 60);
            boolean dup = false;
            for (Item it : out) {
                if (it.node.equals(anc)) {
                    if (it.label.length() < 80) it.label = it.label + " / " + label;
                    dup = true;
                    break;
                }
            }
            if (!dup) out.add(new Item(anc, label));
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) collect(c, out, anc, depth + 1);
        }
    }

    static final Pattern INSTALL_BTN = Pattern.compile("(?iu)(yükle|güncelle|install|update|devam|continue)");

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null || System.currentTimeMillis() > Updater.armedUntil) return;
        String pk = e.getPackageName().toString();
        if (!pk.contains("packageinstaller") && !pk.contains("permissioncontroller")) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) clickByText(root, 0);
    }

    boolean clickByText(AccessibilityNodeInfo n, int depth) {
        if (depth > 25) return false;
        CharSequence t = n.getText();
        if (t != null && n.isEnabled() && INSTALL_BTN.matcher(t.toString().trim()).matches()) {
            AccessibilityNodeInfo c = n;
            while (c != null && !c.isClickable()) c = c.getParent();
            if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo ch = n.getChild(i);
            if (ch != null && clickByText(ch, depth + 1)) return true;
        }
        return false;
    }
    @Override public void onInterrupt() {}

    @Override
    public void onDestroy() {
        instance = null;
        handler.removeCallbacks(resumeMic);
        VoiceService.sleep();
        VoiceService.pause(false);
        if (tts != null) tts.shutdown();
        if (wm != null) {
            if (eyeBox != null) wm.removeView(eyeBox);
            if (panel != null) wm.removeView(panel);
        }
        super.onDestroy();
    }
}

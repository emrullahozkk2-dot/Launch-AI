package com.emo.launchai;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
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
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Reader extends AccessibilityService {
    static final String SYSTEM_PROMPT =
        "Sen deneyimli bir otomotiv elektroniği ve motor tanı asistanısın. "
        + "Kullanıcı bir Launch X431 tanı cihazının ekranından okunan metni ve bir sesli komut gönderir. "
        + "Türkçe, kısa ve net cevap ver. Düz metin yaz: yıldız, diyez, kalın yazı gibi biçim işaretleri kullanma. Ekranda görünen hata kodlarını (DTC), canlı veri değerlerini "
        + "(EGR, DPF, basınç farkı, yakıt trimi vb.), birimleri ve hedef/gerçek değer farklarını yorumla. "
        + "Sonra yapılacak sonraki testi adım adım söyle. Emin olmadığın yerde bunu açıkça belirt. "
        + "Ekranda ilgili veri yoksa uydurma, kullanıcıya hangi ekranı açması gerektiğini söyle. "
        + "Kesin teşhis koyma ve doğrulanmadan parça değişimi önerme; son karar teknisyende.";

    WindowManager wm;
    LinearLayout bar;
    LinearLayout panel;
    TextView panelText;
    TextToSpeech tts;
    boolean ttsReady;
    SpeechRecognizer rec;
    final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                ttsReady = tts.setLanguage(new Locale("tr", "TR")) >= TextToSpeech.LANG_AVAILABLE;
            }
        });

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        Button read = new Button(this);
        read.setText("AI: Oku");
        read.setOnClickListener(v -> analyze("Ekrandaki verileri yorumla."));
        read.setOnLongClickListener(v -> {
            disableSelf();
            return true;
        });
        Button mic = new Button(this);
        mic.setText("AI: Sor");
        mic.setOnClickListener(v -> listenOnce());
        bar.addView(read);
        bar.addView(mic);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.RIGHT;
        p.y = 80;
        wm.addView(bar, p);
    }

    SharedPreferences prefs() {
        return getSharedPreferences("launchai", Context.MODE_PRIVATE);
    }

    // ---------- Sesli komut (tek seferlik) ----------
    void listenOnce() {
        if (tts != null) tts.stop();
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            showPanel("Mikrofon izni yok. Launch AI uygulamasını açıp 'Sesli komut testi' düğmesine bas ve izin ver.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showPanel("Bu cihazda ses tanıma hizmeti bulunamadı.");
            return;
        }
        if (rec != null) {
            rec.destroy();
            rec = null;
        }
        rec = SpeechRecognizer.createSpeechRecognizer(this);
        rec.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) { showPanel("Dinliyorum..."); }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onError(int e) { showPanel("Ses tanıma hatası: " + e + ". Tekrar 'AI: Sor' düğmesine bas."); }
            public void onResults(Bundle b) {
                ArrayList<String> a = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (a != null && !a.isEmpty()) analyze(a.get(0));
                else showPanel("Komut algılanmadı.");
            }
            public void onPartialResults(Bundle b) {}
            public void onEvent(int e, Bundle b) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            rec.startListening(i);
        } catch (Exception e) {
            showPanel("Ses tanıma başlatılamadı.");
        }
    }

    // ---------- Ekranı oku + Claude'a sor ----------
    void analyze(String question) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            showPanel("Ekran okunamadı. Launch ekranı açıkken tekrar dene.");
            return;
        }
        String pkg = String.valueOf(root.getPackageName());
        StringBuilder sb = new StringBuilder();
        try {
            walk(root, sb, 0);
        } finally {
            root.recycle();
        }
        String screen = sb.toString().trim();
        if (screen.isEmpty()) {
            showPanel("Bu ekrandan yazı okunamadı (uygulama: " + pkg + "). Launch ekranı yazıyı erişilebilirliğe açmıyor olabilir.");
            return;
        }
        if (!pkg.startsWith("com.cnlaunch")) {
            screen = "[Not: aktif uygulama Launch olmayabilir: " + pkg + "]\n" + screen;
        }
        askClaude(question, screen, pkg);
    }

    void askClaude(final String question, final String screen, final String pkg) {
        final String key = prefs().getString("key", "").replaceAll("\\s", "");
        if (key.isEmpty()) {
            showPanel("API anahtarı kayıtlı değil, yerel özet:\n\n" + localReport(screen));
            return;
        }
        final String model = prefs().getString("model", "claude-sonnet-5-5");
        showPanel("Claude'a soruluyor...");
        new Thread(() -> {
            String out;
            try {
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("max_tokens", 700);
                body.put("system", SYSTEM_PROMPT);
                JSONArray msgs = new JSONArray();
                JSONObject m = new JSONObject();
                m.put("role", "user");
                m.put("content", "Sesli komut: " + question + "\n\nLaunch ekranından okunan metin (uygulama: " + pkg + "):\n" + screen);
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
                    out = "Claude hatası " + code + ": " + (resp.length() > 300 ? resp.substring(0, 300) : resp);
                } else {
                    JSONArray ca = new JSONObject(resp).getJSONArray("content");
                    StringBuilder t = new StringBuilder();
                    for (int i = 0; i < ca.length(); i++) {
                        JSONObject blk = ca.getJSONObject(i);
                        if ("text".equals(blk.optString("type"))) t.append(blk.optString("text"));
                    }
                    out = t.toString().trim().replaceAll("(?m)^\\s*[*-]\\s+", "- ").replaceAll("[*#`]", "");
                    if (out.isEmpty()) out = "Claude boş cevap döndü.";
                }
            } catch (Exception e) {
                out = "Bağlantı hatası (" + e.getClass().getSimpleName() + "): " + e.getMessage();
            }
            final String result = out;
            handler.post(() -> {
                showPanel(result);
                if (ttsReady && !result.startsWith("Claude hatası") && !result.startsWith("Bağlantı hatası")) {
                    tts.speak(result, TextToSpeech.QUEUE_FLUSH, null, "answer");
                }
            });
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

    String localReport(String data) {
        Matcher m = Pattern.compile("\\b[PCBU][0-3][0-9A-F]{3}\\b", Pattern.CASE_INSENSITIVE).matcher(data);
        Set<String> codes = new LinkedHashSet<>();
        while (m.find()) codes.add(m.group().toUpperCase(Locale.ROOT));
        String s = codes.isEmpty() ? "Arıza kodu tespit edilmedi; bu, arıza olmadığı anlamına gelmez."
            : "Olası DTC kodları: " + codes + ". Araç ve ECU bilgisiyle doğrulayın.";
        return s + "\n\nEkrandan okunan metin:\n" + data;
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
                (int) (getResources().getDisplayMetrics().heightPixels * 0.4f)));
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
    }

    void hidePanel() {
        if (tts != null) tts.stop();
        if (panel != null) panel.setVisibility(View.GONE);
    }

    void walk(AccessibilityNodeInfo n, StringBuilder b, int depth) {
        if (depth > 30 || b.length() > 8000 || n.isPassword()) return;
        CharSequence t = n.getText();
        if (t != null && t.length() > 0) b.append(t).append(" | ");
        else {
            CharSequence d = n.getContentDescription();
            if (d != null && d.length() > 0) b.append(d).append(" | ");
        }
        for (int i = 0; i < n.getChildCount() && b.length() < 8000; i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) {
                walk(c, b, depth + 1);
                c.recycle();
            }
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override
    public void onDestroy() {
        if (rec != null) rec.destroy();
        if (tts != null) tts.shutdown();
        if (wm != null) {
            if (bar != null) wm.removeView(bar);
            if (panel != null) wm.removeView(panel);
        }
        super.onDestroy();
    }
}

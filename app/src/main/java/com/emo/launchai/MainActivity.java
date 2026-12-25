package com.emo.launchai;
import android.app.*; import android.os.*; import android.content.*; import android.content.pm.PackageManager; import android.provider.Settings; import android.speech.tts.TextToSpeech; import android.widget.*; import android.view.*; import android.graphics.Color; import android.graphics.drawable.GradientDrawable; import android.media.*; import java.util.*;
public class MainActivity extends Activity {
 static MainActivity visible; CoreView coreView; FrameLayout root,home; ScrollView settingsPage;
 static void coreState(int s){MainActivity a=visible;if(a!=null&&a.coreView!=null)a.runOnUiThread(()->a.coreView.state(s));}
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 void showSettings(boolean open){settingsPage.setVisibility(open?View.VISIBLE:View.GONE);home.setVisibility(open?View.GONE:View.VISIBLE);}
 void buildHome(){
   root=new FrameLayout(this);root.setBackgroundColor(0xff030a11);
   home=new FrameLayout(this);root.addView(home,new FrameLayout.LayoutParams(-1,-1));
   coreView=new CoreView(this);coreView.state(Reader.currentState);home.addView(coreView,new FrameLayout.LayoutParams(-1,-1));
   coreView.setOnClickListener(v->{if(Reader.isTalking()||VoiceService.liveBusy()){Reader.interruptNow();return;}if(VoiceService.instance==null||!VoiceService.instance.started){startVoice();}else VoiceService.touchWake();});
   coreView.setOnLongClickListener(v->{VoiceService.touchWake();return true;});
   Button gear=new Button(this);gear.setText("⚙");gear.setTextSize(26);gear.setTextColor(0xffb8e3f7);gear.setContentDescription("Ayarlar");
   GradientDrawable bg=new GradientDrawable();bg.setColor(0xff102736);bg.setStroke(dp(1),0xff325367);bg.setCornerRadius(dp(18));gear.setBackground(bg);
   FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(dp(54),dp(54),Gravity.BOTTOM|Gravity.LEFT);gp.setMargins(dp(18),0,0,dp(22));home.addView(gear,gp);gear.setOnClickListener(v->showSettings(true));
   setContentView(root);
 }
 @Override public void onBackPressed(){if(settingsPage!=null&&settingsPage.getVisibility()==View.VISIBLE)showSettings(false);else super.onBackPressed();}
 Switch liveMode; LiveVoice realtimeTest; TextToSpeech tts; boolean ready; TextView status; EditText command, apiKey; final SharedPreferences.OnSharedPreferenceChangeListener voiceStatusListener=(prefs,key)->{if("voice_status".equals(key)&&status!=null)status.setText(prefs.getInt("voice_status_version",0)==VoiceService.STATUS_VERSION?prefs.getString(key,""):"Asistanı başlat.");};
 @Override public void onCreate(Bundle b){super.onCreate(b);setVolumeControlStream(AudioManager.STREAM_MUSIC);buildHome();
 SharedPreferences modePrefs=getSharedPreferences("launchai",MODE_PRIVATE);if(!modePrefs.getBoolean("gemini_primary_v122",false)){modePrefs.edit().putString("ai_provider",ProviderStatus.GEMINI).putBoolean("realtime_enabled",true).putBoolean("gemini_primary_v122",true).apply();VoiceService.keyChanged();}
 LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(18),dp(12),dp(18),dp(24));
 settingsPage=new ScrollView(this);settingsPage.setBackgroundColor(0xff101b26);settingsPage.addView(l);root.addView(settingsPage,new FrameLayout.LayoutParams(-1,-1));settingsPage.setVisibility(View.GONE);
 button(l,"‹  Ana ekrana dön",()->showSettings(false));TextView version=new TextView(this);version.setText("CUDİ AI · Ayarlar · v1.2.2");version.setTextSize(22);l.addView(version);
 status=new TextView(this);status.setText("Vosk Türkçe — asistanı başlat.");l.addView(status);
 tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS){ready=tts.setLanguage(new Locale("tr","TR"))>=TextToSpeech.LANG_AVAILABLE;tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());}});
 Switch quiet=new Switch(this);quiet.setText("Yakın ses filtresi (ortam sesini azalt)");quiet.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("near_voice",true));l.addView(quiet);quiet.setOnCheckedChangeListener((v,on)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("near_voice",on).apply();VoiceService.refreshGate();});
 Switch captions=new Switch(this);captions.setText("Yazılı yanıt ve komut panellerini göster");captions.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("show_transcripts",false));l.addView(captions);captions.setOnCheckedChangeListener((v,on)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("show_transcripts",on).apply();if(!on)Reader.hideWritten();});
 Switch wakeOnly=new Switch(this);wakeOnly.setText("Gürültülü ortam: yalnızca Hey Asistan ile komut");wakeOnly.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("wake_only",false));l.addView(wakeOnly);wakeOnly.setOnCheckedChangeListener((v,on)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("wake_only",on).apply();VoiceService.keyChanged();});
 Switch vision=new Switch(this);vision.setText("İsteğe bağlı görsel ekran analizi (seçili API'ye görüntü gönderir)");vision.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("screen_vision",false));l.addView(vision);vision.setOnCheckedChangeListener((v,on)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("screen_vision",on).apply();});
 button(l,"Medya ses seviyesi",()->{AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);am.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_SAME,AudioManager.FLAG_SHOW_UI);});
 button(l,"Ekran okuyucu ayarları",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
 button(l,"Launch X431 uygulamasını seç ve aç",()->openLaunch());
 Switch screenControl=new Switch(this);screenControl.setText("Sesli ekran kontrolü ve yerel Launch izleme");screenControl.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("screen_control",true));l.addView(screenControl);screenControl.setOnCheckedChangeListener((v,on)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("screen_control",on).apply();if(!on){Reader.interruptNow();stopService(new Intent(this,ScreenCaptureService.class));}});
 Switch autoFaultTap=new Switch(this);autoFaultTap.setText("Arıza koduna dokununca otomatik sesli teşhis");autoFaultTap.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("auto_fault_tap",true));l.addView(autoFaultTap);autoFaultTap.setOnCheckedChangeListener((v,on)->getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("auto_fault_tap",on).apply());
 Switch localOcr=new Switch(this);localOcr.setText("Metinsiz Launch ekranlarında cihazda yazı tanıma (OCR)");localOcr.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("local_screen_ocr",true));l.addView(localOcr);localOcr.setOnCheckedChangeListener((v,on)->getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("local_screen_ocr",on).apply());
 button(l,"Android 10 ekran izleme iznini ver",()->requestScreenCapture());
 button(l,"Ekran paylaşımını durdur",()->{stopService(new Intent(this,ScreenCaptureService.class));Reader.interruptNow();status.setText("Ekran paylaşımı durduruldu.");});
 button(l,"Ses / ekran / API tanı raporu",()->{SharedPreferences p=getSharedPreferences("launchai",MODE_PRIVATE);String report="Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\nSağlayıcı: "+Providers.selected(this)+"\nOpenAI modeli: "+p.getString("openai_model",OpenAIClient.DEFAULT_MODEL)+"\nLaunch: "+LaunchTarget.selected(this)+"\nEkran okuyucu: "+(Reader.instance!=null?"bağlı":"bağlı değil")+"\nEkran paylaşımı: "+p.getString("screen_capture_status","Henüz açılmadı")+"\nSon komut: "+p.getString("last_voice_command","Yok")+"\nEkran: "+p.getString("screen_control_status","Henüz denenmedi")+"\nSon dokunulan kod: "+p.getString("last_fault_tap","Henüz yok")+"\nAPI: "+p.getString("last_api_error","Hata kaydı yok");new AlertDialog.Builder(this).setTitle("Cudi tanı raporu").setMessage(report).setPositiveButton("Kapat",null).setNeutralButton("Kopyala",(d,w)->((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Cudi tanı",report))).show();});
 button(l,"Bluetooth ELM327 adaptörünü seç",()->selectElm());
 button(l,"ELM327 motor taraması",()->{if(Reader.instance!=null)Reader.command("aracı tara");else status.setText("Önce ekran okuyucu servisini aç.");});
 button(l,"Son OBD raporunu göster",()->{try{java.io.File f=new java.io.File(getFilesDir(),"obd-report.txt");if(!f.exists()){status.setText("Henüz rapor yok.");return;}java.io.FileInputStream in=new java.io.FileInputStream(f);String report=Reader.readAll(in);new AlertDialog.Builder(this).setTitle("Son OBD raporu • cihazda saklanır").setMessage(report).setPositiveButton("Kapat",null).show();}catch(Exception e){status.setText("Rapor okunamadı.");}});
 button(l,"Launch ekran erişimini test et",()->{
   if(Reader.instance==null){status.setText("Ekran okuyucu bağlı değil. Erişilebilirlik ayarlarından Launch AI ekran okuyucu servisini aç.");startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));return;}
   ArrayList<android.content.pm.ResolveInfo> all=LaunchTarget.candidates(this);android.content.pm.ResolveInfo chosen=null;
   for(android.content.pm.ResolveInfo a:all)if(a.activityInfo.packageName.equals(LaunchTarget.selected(this))){chosen=a;break;}
   if(chosen==null&&all.size()==1)chosen=all.get(0);
   if(chosen==null){status.setText("Önce doğru Launch X431 uygulamasını seç.");openLaunch();return;}
   if(!LaunchTarget.open(this,chosen)){status.setText("Launch açılamadı.");return;}
   new Handler(Looper.getMainLooper()).postDelayed(()->{Reader r=Reader.instance;String result=r==null?"Ekran okuyucu bağlı değil.":r.screenStatus();getSharedPreferences("launchai",MODE_PRIVATE).edit().putString("last_screen_test",result).putString("voice_status",result).putInt("voice_status_version",VoiceService.STATUS_VERSION).apply();if(r!=null)Reader.say(result);},2500);
 });
 button(l,"Son bağlantı ve ekran hatası",()->{SharedPreferences p=getSharedPreferences("launchai",MODE_PRIVATE);new AlertDialog.Builder(this).setTitle("Bağlantı ve ekran kontrolü").setMessage("API: "+p.getString("last_api_error","Henüz bir hata kaydedilmedi.")+"\n\nEkran: "+p.getString("last_screen_test","Ekran erişim testini yap.")+"\n\nDurum: "+p.getString("voice_status","Hazır değil")).setPositiveButton("Kapat",null).show();});button(l,"Türkçe ses testi",()->say("Launch asistanı hazır."));Switch live=new Switch(this);liveMode=live;live.setText("Canlı sesli sohbet (Gemini / OpenAI)");live.setChecked(getSharedPreferences("launchai",MODE_PRIVATE).getBoolean("realtime_enabled",true));l.addView(live);
 live.setOnCheckedChangeListener((v,checked)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("realtime_enabled",checked).apply();if(!checked)VoiceService.disableLive();status.setText(checked?"Canlı sohbet sonraki uyandırmada açılır.":"Vosk ses tanıma açık; seçili sağlayıcının metin yanıtları kullanılabilir.");});
 button(l,"CUDİ'Yİ BAŞLAT (Hey Asistan ile sohbet)",()->startVoice());button(l,"Ses modelini onar (internetsiz)",()->startVoice(true));button(l,"Asistanı durdur",()->stopVoice());button(l,"Güncellemeyi şimdi kontrol et",()->{status.setText("Güncelleme kontrol ediliyor...");Updater.check(getApplicationContext(),true);});command=new EditText(this);command.setHint("Komut yaz");l.addView(command);button(l,"Yazılı komut testi",()->accept(command.getText().toString()));addProviders(l);apiKey=new EditText(this);apiKey.setHint("Anthropic API anahtarı (sk-ant-...)");apiKey.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);apiKey.setSaveEnabled(false);l.addView(apiKey);button(l,"API anahtarını kaydet",()->{String k=apiKey.getText().toString().replaceAll("\\s","");if(k.isEmpty()){say(getSharedPreferences("launchai",MODE_PRIVATE).getString("key","").isEmpty()?"Kayıtlı anahtar yok.":"Kayıtlı anahtar var.");return;}getSharedPreferences("launchai",MODE_PRIVATE).edit().putString("key",k).apply();apiKey.setText("");selectProvider(ProviderStatus.ANTHROPIC);say("API anahtarı kaydedildi.");});
 EditText openaiKey=new EditText(this);openaiKey.setHint("OpenAI API anahtarı (isteğe bağlı)");openaiKey.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);openaiKey.setSaveEnabled(false);l.addView(openaiKey);
 EditText modelName=new EditText(this);modelName.setHint("OpenAI model adı");modelName.setText(getSharedPreferences("launchai",MODE_PRIVATE).getString("openai_model",OpenAIClient.DEFAULT_MODEL));l.addView(modelName);
 TextView apiStatus=new TextView(this);apiStatus.setText(OpenAIKeyStore.has(this)?"OpenAI anahtarı kayıtlı — bağlantıyı test et.":"OpenAI anahtarı kayıtlı değil.");l.addView(apiStatus);
 button(l,"OpenAI tanı bağlantısını kaydet",()->{
   String k=OpenAIStatus.normalizeKey(openaiKey.getText().toString());String m=modelName.getText().toString().trim();
   if(!OpenAIStatus.validModel(m)){apiStatus.setText("Geçerli model adı gir.");return;}
   try{
     if(!k.isEmpty()&&!OpenAIStatus.plausibleKey(k)){apiStatus.setText("OpenAI anahtarı geçersiz biçimde. platform.openai.com/api-keys üzerinden oluşturulan sk- veya sk-proj- anahtarını gir; sk-ant- kullanma.");return;}
     if(!k.isEmpty()){OpenAIKeyStore.save(this,k);selectProvider(ProviderStatus.OPENAI);VoiceService.keyChanged();}else OpenAIKeyStore.get(this);
     getSharedPreferences("launchai",MODE_PRIVATE).edit().putString("openai_model",m).apply();openaiKey.setText("");
     apiStatus.setText(OpenAIKeyStore.has(this)?(OpenAIKeyStore.encrypted(this)?"Anahtar şifreli kaydedildi. Bağlantıyı test et.":"Mevcut anahtar korundu; cihaz şifreleme desteği kontrol edilmeli."):"Önce API anahtarını gir.");
   }catch(Exception e){apiStatus.setText("Anahtar güvenli kaydedilemedi. Önceki kayıt değiştirilmedi.");}
 });
 Button test=new Button(this);test.setText("OpenAI bağlantısını test et");l.addView(test);
 test.setOnClickListener(v->{
   final String model=getSharedPreferences("launchai",MODE_PRIVATE).getString("openai_model",OpenAIClient.DEFAULT_MODEL);
   test.setEnabled(false);apiStatus.setText("OpenAI bağlantısı test ediliyor: "+model);
   new Thread(()->{
     OpenAIClient.Result result;
     try{result=OpenAIClient.request(OpenAIKeyStore.get(this),model,"Türkçe tek kısa cümle yaz.","Bağlantı testidir. Bağlantı başarılı yaz.",true);}
     catch(Exception e){result=new OpenAIClient.Result("OpenAI anahtarı okunamadı; yeniden kaydet.",true);}
     final OpenAIClient.Result done=result;
     runOnUiThread(()->{if(isDestroyed())return;test.setEnabled(true);apiStatus.setText(done.error?done.text:"OpenAI bağlantısı başarılı • "+model+" • "+(OpenAIKeyStore.encrypted(this)?"Anahtar şifreli":"Mevcut anahtar korundu"));});
   },"openai-test").start();
 });
 Button rtTest=new Button(this);rtTest.setText("OpenAI Realtime canlı ses bağlantısını test et");l.addView(rtTest);
 rtTest.setOnClickListener(v->{
   final String key;
   try{key=OpenAIStatus.normalizeKey(OpenAIKeyStore.get(this));}catch(Exception e){apiStatus.setText("RT-KEY: Kayıtlı anahtar okunamadı; yeniden kaydet.");return;}
   if(!OpenAIStatus.plausibleKey(key)){apiStatus.setText("RT-KEY: Önce doğru OpenAI proje API anahtarını kaydet.");return;}
   if(realtimeTest!=null){apiStatus.setText("Diğer canlı ses testinin bitmesini bekle.");return;}
   rtTest.setEnabled(false);apiStatus.setText("Canlı ses bağlantısı ve tablet ses çıkışı kontrol ediliyor...");
   try{
     realtimeTest=new RealtimeVoice(key,RealtimeStatus.DEFAULT_MODEL,"",new RealtimeVoice.Listener(){
       public void ready(){if(isDestroyed())return;apiStatus.setText("Realtime bağlantısı ve ses çıkışı hazır. Mikrofon verisi gönderilmedi. Cudi'yi uyandırarak sohbeti dene.");rtTest.setEnabled(true);if(realtimeTest!=null){realtimeTest.close();realtimeTest=null;}}
       public void failed(String reason){if(isDestroyed())return;apiStatus.setText(reason+(reason.startsWith("RT-401")?" Yeni OpenAI proje anahtarı oluşturup kaydet.":""));rtTest.setEnabled(true);realtimeTest=null;}
       public void state(int state){} public void heard(String text){} public String tool(String action,String q){return "Test modu";} public void answer(String text){} public void sleep(){}
     },true);
   }catch(Exception e){rtTest.setEnabled(true);apiStatus.setText("RT-INIT: Canlı ses testi başlatılamadı.");}
 });
 button(l,"OpenAI API anahtarı oluştur / kontrol et",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://platform.openai.com/api-keys")));}catch(Exception e){apiStatus.setText("platform.openai.com/api-keys adresini tarayıcıdan aç.");}});
 button(l,"OpenAI anahtarını kaldır",()->{OpenAIKeyStore.remove(this);VoiceService.keyChanged();openaiKey.setText("");apiStatus.setText("OpenAI anahtarı kaldırıldı.");});
 TextView privacy=new TextView(this);privacy.setText("Seçilen hata kodu, ekran açıklaması ve sorunuz ayarlı API sağlayıcısına gönderilir. Dokunulan arızanın ayrıntılı analizi için seçili API kullanılır; bağlantı yoksa yerel kılavuz devreye girer. Dokunma analizi Launch ekranını kapatmaz. Açık API bağlantı testi küçük ücretli bir istek gönderir. Canlı modda yalnızca uyandırdıktan sonra mikrofon sesi seçtiğin Gemini veya OpenAI API’ye gönderilir; sohbeti bitir dediğinde bağlantı kapanır. Ücretsiz kota sınırlıdır; ücretli projelerde kullanım ücretlenebilir. Gemini ücretsiz hizmetinde veriler ürün geliştirmek için kullanılabilir; yalnızca kişisel test için kullan, müşteri verisi ve plaka/VIN içeren görüntüler gönderme. Gemini/Groq/OpenAI anahtarları cihazda şifrelenir. Vosk modunu anahtarsız kullanabilirsin.");l.addView(privacy);
 button(l,"Parça fotoğrafı seç ve analiz et",()->{Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("image/*");try{startActivityForResult(i,70);}catch(Exception e){status.setText("Fotoğraf seçici bulunamadı.");}});
 button(l,"Kamerayla parça fotoğrafı çek",()->{Intent i=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);try{startActivityForResult(i,71);}catch(Exception e){status.setText("Kamera uygulaması bulunamadı.");}});
 
 if(getIntent().getBooleanExtra("request_screen_capture",false)){getIntent().removeExtra("request_screen_capture");new Handler().postDelayed(()->requestScreenCapture(),300);}
 }
 final String[] providerIds={ProviderStatus.GEMINI,ProviderStatus.GROQ,ProviderStatus.OPENAI,ProviderStatus.ANTHROPIC,ProviderStatus.OFFLINE};
 Spinner providerSpinner;
 void selectProvider(String p){
   if(!Providers.selected(this).equals(p))Providers.select(this,p);
   if(providerSpinner!=null)for(int i=0;i<providerIds.length;i++)if(providerIds[i].equals(p))providerSpinner.setSelection(i);
 }
 void addProviders(LinearLayout l){
   TextView heading=new TextView(this);heading.setText("Yapay zekâ sağlayıcısı");heading.setTextSize(20);l.addView(heading);
   providerSpinner=new Spinner(this);
   ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Gemini • canlı ses + fotoğraf","Groq • Vosk + hızlı metin","OpenAI • canlı ses + fotoğraf","Anthropic • Vosk + metin","Yerel / API olmadan • Vosk"});
   adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);providerSpinner.setAdapter(adapter);l.addView(providerSpinner);
   for(int i=0;i<providerIds.length;i++)if(providerIds[i].equals(Providers.selected(this)))providerSpinner.setSelection(i);
   providerSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
     public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int pos,long id){if(!Providers.selected(MainActivity.this).equals(providerIds[pos]))Providers.select(MainActivity.this,providerIds[pos]);}
     public void onNothingSelected(android.widget.AdapterView<?> a){}
   });
   button(l,"Gemini + canlı sohbeti etkinleştir",()->{selectProvider(ProviderStatus.GEMINI);getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("realtime_enabled",true).apply();if(liveMode!=null)liveMode.setChecked(true);VoiceService.keyChanged();status.setText(OpenAIKeyStore.hasProvider(this,ProviderStatus.GEMINI)?"Gemini seçildi. Hey Asistan diyerek dene.":"Gemini seçildi. API anahtarını kaydet; o zamana kadar yerel komutlar çalışır.");});
   button(l,"API olmadan kullan (yerel mod)",()->{selectProvider(ProviderStatus.OFFLINE);if(liveMode!=null)liveMode.setChecked(false);VoiceService.disableLive();status.setText("Yerel mod: Vosk, ekran ve cihaz komutları, sınırlı araç açıklamaları. Türkçe cihaz sesi gerekli.");});
   button(l,"Son sesli yanıtı göster",()->{Reader r=Reader.instance;new AlertDialog.Builder(this).setTitle("Son yanıt").setMessage(r==null||r.lastResponse.isEmpty()?"Henüz yanıt yok.":r.lastResponse).setPositiveButton("Kapat",null).show();});
   button(l,"Ücretsiz çevrimdışı eSpeak ses motoru",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://f-droid.org/packages/com.reecedunn.espeak/")));}catch(Exception e){status.setText("f-droid.org/packages/com.reecedunn.espeak/");}});
   button(l,"Android Türkçe çevrimdışı ses ayarları",()->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}});
   providerSection(l,ProviderStatus.GEMINI,"https://aistudio.google.com/apikey");
   providerSection(l,ProviderStatus.GROQ,"https://console.groq.com/keys");
 }
 void providerSection(LinearLayout l,String provider,String link){
   String label=ProviderStatus.label(provider);
   EditText field=new EditText(this);field.setHint(label+" API anahtarı");field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);field.setSaveEnabled(false);l.addView(field);
   TextView info=new TextView(this);info.setText(OpenAIKeyStore.hasProvider(this,provider)?label+" anahtarı kayıtlı.":label+" anahtarı kayıtlı değil.");l.addView(info);
   button(l,label+" anahtarını kaydet ve seç",()->{
     String k=ProviderStatus.normalizeKey(field.getText().toString());
     if(k.isEmpty()&&OpenAIKeyStore.hasProvider(this,provider)){selectProvider(provider);if(ProviderStatus.GEMINI.equals(provider)&&liveMode!=null)liveMode.setChecked(true);info.setText(label+" seçildi.");return;}
     if(!ProviderStatus.validKey(provider,k)){info.setText(label+" API anahtarının biçimi geçersiz. "+(provider.equals(ProviderStatus.GEMINI)?"AQ. veya AIza ile başlayan tam anahtarı kopyala.":"gsk_ ile başlayan anahtarı gir."));return;}
     try{OpenAIKeyStore.saveProvider(this,provider,k);selectProvider(provider);if(ProviderStatus.GEMINI.equals(provider)&&liveMode!=null)liveMode.setChecked(true);VoiceService.keyChanged();field.setText("");info.setText(label+" seçildi. Anahtar şifreli kaydedildi; bağlantıyı test et.");}
     catch(Exception e){info.setText("Anahtar güvenli kaydedilemedi. Önceki kayıt korundu.");}
   });
   Button test=new Button(this);test.setText(label+" bağlantısını test et");l.addView(test);
   test.setOnClickListener(v->{test.setEnabled(false);info.setText(label+" metin bağlantısı test ediliyor...");
     new Thread(()->{
       OpenAIClient.Result r;try{r=Providers.request(provider,Providers.key(this,provider),"Türkçe tek kısa cümle yaz.","Bağlantı testi: Hazırım yaz.",null);}
       catch(Exception e){r=Providers.error("Anahtar okunamadı. Yeniden kaydet.");}
       final OpenAIClient.Result done=r;runOnUiThread(()->{if(isDestroyed())return;test.setEnabled(true);info.setText(done.error?done.text:label+" bağlantısı başarılı.");});
     },"cudi-api-test").start();
   });
   if(provider.equals(ProviderStatus.GEMINI)){
     Button auth=new Button(this);auth.setText("Gemini anahtarını doğrula (Google)");l.addView(auth);
     auth.setOnClickListener(v->{auth.setEnabled(false);info.setText("Google anahtarı kontrol ediliyor...");
       new Thread(()->{
         OpenAIClient.Result r;try{r=Providers.verifyGeminiKey(Providers.key(this,provider));}
         catch(Exception e){r=Providers.error("Anahtar okunamadı. Yeniden kaydet.");}
         final OpenAIClient.Result done=r;runOnUiThread(()->{if(isDestroyed())return;auth.setEnabled(true);info.setText(done.text);});
       },"cudi-gemini-auth").start();
     });
     Button live=new Button(this);live.setText("Gemini canlı ses bağlantısını test et");l.addView(live);
     live.setOnClickListener(v->{
       String k;try{k=Providers.key(this,provider);}catch(Exception e){info.setText("Anahtar okunamadı.");return;}
       if(!ProviderStatus.validKey(provider,k)){info.setText("Önce Gemini API anahtarını kaydet.");return;}
       if(realtimeTest!=null){info.setText("Diğer canlı ses testinin bitmesini bekle.");return;}
       live.setEnabled(false);info.setText("Gemini Live oturumu ve tablet ses çıkışı kontrol ediliyor...");
       try{realtimeTest=new GeminiVoice(k,"",new RealtimeVoice.Listener(){
         public void ready(){if(isDestroyed())return;info.setText("Gemini Live ve ses çıkışı hazır. Mikrofon verisi gönderilmedi.");live.setEnabled(true);if(realtimeTest!=null){realtimeTest.close();realtimeTest=null;}}
         public void failed(String reason){if(isDestroyed())return;info.setText(reason);live.setEnabled(true);realtimeTest=null;}
         public void state(int state){} public void heard(String text){} public String tool(String action,String q){return "Test";} public void answer(String text){} public void sleep(){}
       },true);}catch(Exception e){live.setEnabled(true);info.setText("Gemini canlı ses testi başlatılamadı.");}
     });
   }
   button(l,label+" API anahtarı oluştur",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(link)));}catch(Exception e){info.setText(link);}});
   button(l,label+" anahtarını kaldır",()->{OpenAIKeyStore.removeProvider(this,provider);if(Providers.selected(this).equals(provider))VoiceService.keyChanged();field.setText("");info.setText(label+" anahtarı kaldırıldı.");});
 }
 void selectElm(){
   if(android.os.Build.VERSION.SDK_INT>=31&&checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},81);status.setText("Bluetooth iznini verdikten sonra adaptör seçimini yeniden aç.");return;}
   try{
     android.bluetooth.BluetoothManager manager=(android.bluetooth.BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
     android.bluetooth.BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
     if(adapter==null||!adapter.isEnabled()){status.setText("Bluetooth'u aç ve ELM327 adaptörünü Android ayarlarında eşleştir.");startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}
     java.util.ArrayList<android.bluetooth.BluetoothDevice> devices=new java.util.ArrayList<>(adapter.getBondedDevices());
     if(devices.isEmpty()){status.setText("Önce ELM327 adaptörünü Bluetooth ayarlarından eşleştir.");startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}
     String[] names=new String[devices.size()];for(int i=0;i<names.length;i++)names[i]=devices.get(i).getName()+" • "+devices.get(i).getAddress();
     new AlertDialog.Builder(this).setTitle("ELM327 • klasik Bluetooth SPP").setItems(names,(d,index)->{getSharedPreferences("launchai",MODE_PRIVATE).edit().putString("elm_address",devices.get(index).getAddress()).apply();status.setText("ELM327 seçildi. Kontak açıkken ‘aracı tara’ de. BLE adaptörler ve Launch VCI bu bağlantıyla desteklenmez.");}).setNegativeButton("İptal",null).setNeutralButton("ELM bağlantısını kaldır",(d,w)->getSharedPreferences("launchai",MODE_PRIVATE).edit().remove("elm_address").apply()).show();
   }catch(Exception e){status.setText("Bluetooth cihazları okunamadı. İzni ve eşleştirmeyi kontrol et.");}
 }
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());l.addView(b);}
 void say(String s){status.setText(s);if(Reader.instance!=null)Reader.say(s);else status.setText("Önce ekran okuyucuyu aç. Çevrimdışı Türkçe ses motorunu ayarlardan yükle.");}
 void requestScreenCapture(){
   if(ScreenCaptureService.instance!=null){status.setText("Ekran paylaşımı zaten açık.");return;}
   if(Build.VERSION.SDK_INT>=30){status.setText("Android 11+ için ekran okuyucunun görüntü alma yeteneği kullanılır. Ekran okuyucuyu etkinleştir.");return;}
   try{android.media.projection.MediaProjectionManager manager=(android.media.projection.MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);startActivityForResult(manager.createScreenCaptureIntent(),92);}catch(Exception e){status.setText("Android ekran paylaşımı izni açılamadı.");}
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(intent.getBooleanExtra("request_screen_capture",false)){intent.removeExtra("request_screen_capture");requestScreenCapture();}}
 @Override protected void onActivityResult(int request,int result,Intent data){
 super.onActivityResult(request,result,data);
 if(request==92){if(result==RESULT_OK&&data!=null){Intent service=new Intent(this,ScreenCaptureService.class).putExtra("token",data);startForegroundService(service);status.setText("Yerel ekran kontrolü başlatılıyor...");}else{status.setText("Ekran paylaşımı onaylanmadı.");if(Reader.instance!=null)Reader.instance.screenCaptureDenied();}return;}
 if(result!=RESULT_OK||data==null||(request!=70&&request!=71))return;
 status.setText("Seçilen fotoğraf inceleniyor...");
 final String question=command.getText().toString();
 new Thread(()->{
   OpenAIClient.Result answer;
   try{
     android.graphics.Bitmap image;
     if(request==71){image=(android.graphics.Bitmap)data.getExtras().get("data");}
     else {android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){android.graphics.BitmapFactory.decodeStream(in,null,opts);}opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1600)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){image=android.graphics.BitmapFactory.decodeStream(in,null,opts);}}
     if(image==null)throw new java.io.IOException();
     java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();image.compress(android.graphics.Bitmap.CompressFormat.JPEG,82,bytes);image.recycle();
     answer=Providers.vision(this,question,android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP));
   }catch(Exception e){answer=new OpenAIClient.Result("Fotoğraf okunamadı veya seçilen API anahtarı eksik.",true);}
   final OpenAIClient.Result done=answer;runOnUiThread(()->{if(isDestroyed())return;status.setText(done.error?done.text:"Fotoğraf analizi hazır.");new AlertDialog.Builder(this).setTitle("Parça analizi").setMessage(done.text).setPositiveButton("Kapat",null).setNeutralButton("Sesli oku",(x,y)->say(done.text)).show();});
 },"cudi-photo").start();
 }
 void accept(String s){String n=s.trim().toLowerCase(new Locale("tr","TR"));if(n.isEmpty())return;if(Reader.instance!=null){Reader.command(s);return;}if(n.equals("launch uygulamasını aç")||n.equals("launch aç")){openLaunch();return;}say("Komut alındı: "+s);}
 void openLaunch(){
   ArrayList<android.content.pm.ResolveInfo> matches=LaunchTarget.candidates(this);
   if(matches.isEmpty()){say("Launch X431 uygulaması bulunamadı.");return;}
   String[] labels=new String[matches.size()];
   for(int i=0;i<labels.length;i++){android.content.pm.ResolveInfo a=matches.get(i);labels[i]=a.loadLabel(getPackageManager())+" ("+a.activityInfo.packageName+")";}
   new AlertDialog.Builder(this).setTitle("Kullanılacak Launch X431 uygulamasını seç").setItems(labels,(d,i)->{if(!LaunchTarget.open(this,matches.get(i)))say("Launch açılamadı.");}).setNegativeButton("İptal",null).show();
 }
 boolean repairPending;
 void startVoice(){startVoice(false);}
 void startVoice(boolean repair){repairPending=repair;if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},3);return;}getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("auto",true).putInt("voice_status_version",VoiceService.STATUS_VERSION).putString("voice_status","v1.2.2 — ses modeli hazırlanıyor.").apply();Intent i=new Intent(this,VoiceService.class);i.putExtra(VoiceService.REPAIR_MODEL,repair);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);status.setText(repair?"Türkçe ses modeli APK içinden yeniden kuruluyor.":"Asistan başlatıldı. Model kontrol ediliyor; bir kez Hey Asistan de.");}
 void stopVoice(){getSharedPreferences("launchai",MODE_PRIVATE).edit().putBoolean("auto",false).putInt("voice_status_version",VoiceService.STATUS_VERSION).putString("voice_status","Asistan durduruldu.").apply();stopService(new Intent(this,VoiceService.class));status.setText("Asistan durduruldu.");}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==3){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startVoice(repairPending);else status.setText("Mikrofon izni verilmedi.");}}
 @Override protected void onResume(){super.onResume();visible=this;coreView.state(Reader.currentState);SharedPreferences prefs=getSharedPreferences("launchai",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(voiceStatusListener);String s=prefs.getString("voice_status","");if(prefs.getInt("voice_status_version",0)==VoiceService.STATUS_VERSION&&!s.isEmpty()&&status!=null)status.setText(s);}
 @Override protected void onPause(){getSharedPreferences("launchai",MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(voiceStatusListener);if(visible==this)visible=null;super.onPause();}
 @Override protected void onDestroy(){if(realtimeTest!=null)realtimeTest.close();if(tts!=null)tts.shutdown();super.onDestroy();}
}




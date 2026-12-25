# Android 10 Launch ekran kontrolü – v1.2.0

## Bildirilen sorun ve kodda bulunan nedenler

“Launch aç” Android uygulama başlatma intent'iyle çalışıyordu. “Yerel tanılamaya gir” ise farklı bir yoldan ekran öğesi bulmaya çalışıyordu. Bu nedenle ilk komutun çalışması ikinci yolun sağlam olduğunu göstermiyordu.

1. `Reader.liveTool` içindeki `open_launch`, `local_diagnosis`, `back` ve `home` eylemleri gerçek eylem yürütmüyordu. Yalnızca “yerel komut cihazda işlenir” metni döndürüyordu. Model buradan sonuç üretebiliyor, fakat düğmeye basılmıyordu.
2. Ekran öğesi toplama yalnızca `isClickable` işaretli düğmeleri veya bunların çocuklarını topluyordu. Görünen fakat yanlış etiketlenmiş Launch yazıları atlanıyordu.
3. Ekran kökünün `isVisibleToUser` değeri false olduğunda bütün alt ağaç eleniyordu. Alt düğümler ayrı kontrol edilmiyordu.
4. `ACTION_CLICK` başarısız olduğunda fiziksel dokunmaya karşılık gelen `dispatchGesture` yolu yoktu. Erişilebilirlik hizmeti dokunma yeteneğini de bildirmiyordu.
5. Eski görsel ekran analizi `takeScreenshot` kullandığından Android 11/API 30 ve üstüyle sınırlıydı. Kullanıcının Android 10/API 29 cihazı bu yoldan yararlanamıyordu.
6. Tek tıklama sonrası ekran geçişi doğrulanmıyordu. Otomatik menü gezinmesi için tamamlanma, iptal ve tekrar sınırları yoktu.
7. Canlı ses modelinin genel menü/düğme için bir araç eylemi yoktu. Yerel sınıflandırıcıdan kaçan komut sohbet cevabına dönüşebiliyordu.

Bunlar kaynak kodunda doğrulanan sorunlardır. Kullanıcının tabletindeki bütün hataların tek nedeni oldukları ileri sürülmez; cihaz günlükleri ve gerçek Launch arayüzü burada bağlı değildir.

## Yeni davranış

- Vosk, tamamlanmış bulut dökümü ve canlı model araç çağrısı aynı cihaz komut yolunu kullanır. Kaynaklar arasında aynı niyetin 3,5 saniye içinde tekrarı ikinci dokunmayı önler. Kullanıcının aynı kaynaktan tekrar verdiği komut engellenmez.
- Görünen Launch yazıları, açıklamaları ve tıklanabilir üst öğeleri toplanır. Türkçe ekler ve Local Diagnosis / Yerel Tanılama gibi menü eşdeğerleri yerelde eşleştirilir.
- Önce Android düğme eylemi denenir. Gerekirse sınırları yeniden kontrol edilen düğmenin ortasına dokunma gönderilir. API modeli koordinat üretemez.
- Ekran değişmezse yerel düğmede en fazla bir ek dokunma denenir. Geçiş doğrulanamazsa “açıldı” diye bildirilmez. Görsel düğmeler yeniden OCR ile kontrol edilir.
- Menü araması 45 saniye, en fazla 10 eylem ve üç kaydırma ile sınırlıdır. Yeni komut ve “dur” bekleyen işlemleri iptal eder. Asenkron OCR veya Android dokunma geri çağrısı gelmese de bağımsız zaman aşımı çalışır.
- Birden fazla eşleşme varsa seçenekler numaralandırılır. Aynı ekranda “ikinci düğmeye bas” gibi seçim yapılabilir. Ekran değiştiyse eski numara kullanılmaz.
- “Launch aç ve yerel tanılamaya gir ve BMW seç” gibi en fazla altı açık gezinme adımı sırayla uygulanır. Hedef marka/sistem ise görünür yerel tanılama girişine önce girilebilir. Rastgele ara düğmeler denenmez.
- Asistan uyanıkken Launch ekranı saniyede bir yerelde gözlenir. Android ekran ağacı boşsa ve görüntü izni açıksa OCR en sık 2,5 saniyede bir çalışır. Navigasyon sırasında aynı gözlemci ikinci bir işlem başlatmaz. Pasif gözlem kendi kendine menüye basmaz.
- Menü açma ve OCR için OpenAI, Claude veya Gemini kredisi gerekmez. Tanı açıklaması, sohbet ve internet araştırması seçili sağlayıcının API erişimine bağlıdır.

## Android 10'da ilk kurulum

1. Uygulama içinden v1.2.0 güncellemesini kur.
2. Erişilebilirlikte Launch AI ekran okuyucunun açık olduğunu kontrol et. Güncellemeden sonra Android dokunma yeteneğini yenilemediyse hizmeti kapatıp aç.
3. Cudi ayarlarında **Sesli ekran kontrolü ve yerel Launch izleme** ile **Metinsiz Launch ekranlarında cihazda yazı tanıma** açık olsun.
4. **Android 10 ekran izleme iznini ver** düğmesini kullan veya “ekran kontrolünü başlat” de. Android'in ekran paylaşımı onayı bir kez kullanıcı tarafından verilmelidir. Uygulama bu sistem onayına kendiliğinden basmaz. Metin ağacı çalışan ekranlarda OCR izni olmadan da gezinme yapılır.
5. İlk deneme: “Hey Cudi, Launch aç”, ardından “yerel tanılamaya gir”. Marka ekranı gelince markanın adını söyle: “BMW seç”. “Aşağı kaydır”, “geri dön” ve “ekranı oku” kullanılabilir.

Görüntü izleme açıkken bildirim görünür ve oradan durdurulabilir. Android izin oturumunu bitirirse veya tablet yönü değişirse yeniden izin gerekebilir. Görüntüler dosyaya kaydedilmez ve yerel OCR tarafından API sağlayıcısına gönderilmez. Ayrı, kullanıcı tarafından açılmış bulut görsel analiz özelliği önceki davranışını korur.

## Araç işlemlerinin kapsamı

Bu denetleyici Launch'ın görünür okunabilir menülerini yönetir. Korumalı ekranlar, parola alanları, belirsiz hedefler, okunamayan yazılar veya başarısız Android dokunmaları için başarı vaat edilmez. Farklı uygulamaya geçildiğinde Launch arka planına dokunulmaz.

Kodlama, ECU yazma, adaptasyon, aktif test ve emisyon sistemi değiştirme düğmeleri genel gezinmeden çalıştırılmaz. Standart motor OBD hata silme, önceki sürümdeki ayrı ELM327 rapor + onay + hız/devir doğrulama yolunda kalır. Genel “Evet/Tamam/Devam” komutu bir yazma/silme ekranını onaylayamaz.

## API hata ayrımı

Kayıtlı birden fazla anahtar bulunabilir; her istek ayarlarda seçili sağlayıcıya gider. Diğer sağlayıcıya gizlice otomatik geçiş yapılmaz.

- OpenAI 401: anahtar veya kimlik doğrulaması. Yazılımla anahtara yetki kazandırılamaz.
- OpenAI 403: proje/model erişimi.
- OpenAI 404: seçili model bulunamaması veya erişilememesi. Bu sürüm aynı OpenAI anahtarıyla `gpt-4.1-mini` modelini bir kez dener.
- OpenAI 429: bütçe/kredi veya istek kotası. Tekrarlanan otomatik istek yoktur.
- Claude kredi yetersizliği: sağlayıcı kredisi yenilenmeli veya ayarlardan kullanılabilir sağlayıcı seçilmelidir. Yerel menü denetleyicisini durdurmaz.

Kullanıcının OpenAI anahtarı bu geliştirme ortamında bulunmadığı için cihazdaki kesin başarısızlık nedeni doğrulanamadı. **Ses / ekran / API tanı raporu** Android sürümü, seçili sağlayıcı/model, son duyulan komut, ekran kontrol durumu ve son API hatasını gösterir. Anahtarları göstermez. Raporun kopyalanması kullanıcı eylemidir.

## Testler ve sınırlar

`NavigationTest`: Türkçe komut, menü eşdeğerleri, ekler, güvenli hedef seçimi, sıra numarası, komut zinciri, Vosk/bulut/araç tekilleştirme ve API hata yedeği.

`NavigationFlowTest`: üretimdeki `ScreenNavigator` kodu değiştirilmeden sahte Android/ekran taşıyıcısına bağlanır. Yerel düğme, Android 10 OCR düğmesi, geçiş doğrulama, bir dokunmalık yedek, belirsiz seçim, iptal, eski ekran, parola ekranı ve ekran paylaşımı izni olmadan dokunmama senaryolarını çalıştırır. Bu test gerçek Android veya gerçek Launch testi değildir.

GitHub Actions ayrıca mevcut ses/OBD/API testlerini, Android APK derlemesini, paketlenmiş Vosk modeli ve APK imza kontrollerini çalıştırır. Gerçek X431 Pro3S+ Android 10, mikrofon, ekran paylaşımı, OCR doğruluğu ve Launch'ın özel tuşları cihaz üzerinde ayrıca doğrulanmalıdır.

## İncelenen resmi kaynaklar

- [Android AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService): düğme eylemleri, dokunma hareketleri, API 30 ekran görüntüsü ve gerekli yetenekler.
- [Android AccessibilityServiceInfo](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo): ek görünüm ve resource ID bayrakları.
- [Android MediaProjection](https://developer.android.com/media/grow/media-projection): kullanıcı onayı, görüntü yakalama oturumu ve ön plan hizmeti.
- [Google ML Kit Android metin tanıma](https://developers.google.com/ml-kit/vision/text-recognition/v2/android): uygulamaya paketli, cihazda çalışan Latin metin tanıma modeli.
- [OpenAI GPT-4.1 mini](https://developers.openai.com/api/docs/models/gpt-4.1-mini): metin/görsel giriş ve Chat Completions desteği.

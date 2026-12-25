# Launch AI / Cudi v1.2.3

## v1.2.3 — Manuel arıza koduna dokunarak teşhis

Launch X431'de manuel tarama yap ve istediğin arıza satırına dokun. Cudi ekran okuyucusu etkinse **Arıza koduna dokununca otomatik sesli teşhis** varsayılan olarak açıktır; uyandırma kelimesi gerekmez. Liste kendiliğinden seslendirilmez, eski “hata kodlarını oku” sesli komutu korunur. Seçilen kod, ekrandaki anlamı ve varsa görünür araç/model/motor bilgisi seçili API'ye gönderilir (VIN gizlenir); API başarısız olursa yerel teşhis kılavuzu konuşur. Dokunma analizi Launch ekranını kapatmaz; son yanıt Cudi ayarlarında okunabilir.
- Android 10'da erişilebilir metin sunmayan ekranlar için ekran paylaşımı iznini aç. Yerel OCR yalnızca önceki arıza listesinden tek bir kodun ayrıntı ekranına geçişi belirleyebiliyorsa analiz yapar. Launch hiçbir seçimi veya ayrıntı ekranını erişilebilir kılmıyorsa hangi satıra dokunulduğu güvenilir biçimde belirlenemez.
- P/B/C/U türü kodların yanı sıra açık arıza listesinde açıklamalı beş haneli üretici kodları tanınır. Belirsiz seçimde tahmin yapılmaz. Otomatik kod silme/programlama yoktur.
- Ayrıntılı çevrimiçi analiz mevcut Gemini/API anahtarını kullanır. Anahtarsız yerel açıklama sınırlı bir referanstır; Türkçe çevrimdışı cihaz sesi kurulu olmalıdır.

## Android 10 sesli ekran kontrolü düzeltmesi

Canlı ses araçları artık gerçek cihaz komutunu çalıştırır. Menü açma internet ve API kredisinden bağımsızdır. Yerel tanılama/marka/menü adları, düğmeye basma, kaydırma ve sıralı komutlar gözle–eşleştir–dokun–doğrula akışına bağlandı. Android 10 için kullanıcı onaylı ekran paylaşımı ve paketli yerel OCR eklendi. Görüntüler yerel OCR için sunucuya gönderilmez.

Android 10'da Cudi ayarlarından **Android 10 ekran izleme iznini ver** seçeneğini bir kez onaylayın. “Launch aç ve yerel tanılamaya gir”, “BMW seç”, “aşağı kaydır” ve “ikinci düğmeye bas” örnek komutlardır. Kontrol uyanık oturumda Launch ile sınırlıdır; yazma/silme ve korumalı ekranlar genel gezinmeyle onaylanmaz.

[Ayrıntılı hata incelemesi, kurulum, API ayrımı, testler ve resmi kaynaklar](docs/voice-screen-control.md).

## Yeni: sesli araştırma ve doğrudan ELM327

- X431 Pro3S+ üzerinde Android Bluetooth ayarlarından **klasik Bluetooth SPP ELM327** adaptörünü eşleştir. Cudi ayarlarında Bluetooth ELM327 adaptörünü seç ve Android 12+ Bluetooth bağlantı iznini ver. BLE adaptörler ve Launch DBScar/VCI protokolü bu sürücünün kapsamında değildir.
- “Hey Cudi, aracı tara”: standart motor OBD kayıtlı/bekleyen/kalıcı kodlarını okur. ABS, airbag, şanzıman veya markaya özel tam sistem taraması değildir; bunlar için mevcut Launch ekran araçlarını kullan.
- “Canlı değerleri kontrol et” veya “canlı verileri oku ve yorumla”: ECU'nun desteklediği devir, hız, su/hava sıcaklığı, MAP, MAF, yük, gaz kelebeği, yakıt düzeltmesi ve modül voltajını örnekler. Desteklenmeyen değer uydurulmaz; ölçümler sırayla alınır, sürekli izleme değildir. Yorum için seçili sağlayıcının API anahtarı gerekir.
- “Hata kodlarını sil”: önce gerçek kod raporunu cihazda saklar, ardından 30 saniyelik **ekrandan onay** açar. Silmeden hemen önce hız ve devrin sıfır olarak okunması gerekir. Eksik/uyumsuz yanıt silmeyi engeller. Silme freeze-frame ve emisyon readiness kayıtlarını sıfırlayabilir; ön rapor yalnızca kod listesidir, tüm ECU belleğinin yedeği değildir. Kalıcı kodları temizlemez ve arızayı onarmaz. Onay veya sonuç belirsizse otomatik tekrar yapılmaz.
- “Dur” işlemi ve adaptör bağlantısını iptal eder. Sonuçlar zaman aşımıyla sınırlandırılır. Son rapor ayarlardan okunur; `obd-before-clear.txt` silmeden önceki kod listesini, `obd-report.txt` son tamamlanan sonucu uygulamanın özel dosyalarında saklar. Her dosya sonraki aynı tür işlemde yenilenir. Rapor yalnızca analiz isteğinde seçili AI sağlayıcısına bağlam olarak gönderilebilir.
- “Bugünün haberlerini oku”, “P0171 için internetten araştırma yap”: **OpenAI seçiliyken** Responses web_search ile kaynaklı araştırma, Türkçe sesli özet ve her zaman görünen tıklanabilir kaynaklar. Seçilmeyen sağlayıcıya otomatik geçiş yoktur. Arama API'si ayrıca ücretlidir; internet, geçerli API anahtarı ve `gpt-6.3-astra` erişimi gerekir. Kaynak veya tamamlanmış arama yoksa güncel bilgi olarak yanıt verilmez. Haberler özetlenir, makalelerin tamamı okunmaz.
- “Chrome aç”, “YouTube aç”, “Launch aç”, ekran okuma ve mevcut Launch menü komutları korunur. Her Android uygulamasının her işlevini otomatik kullanma veya desteklenmeyen ECU fonksiyonları vaat edilmez.

Protokol/komut ve araştırma yanıt testleri CI'da çalışır. Android APK derlemesi ayrıca yapılır. Gerçek X431 Pro3S+, seçilen ELM327, Bluetooth izin akışı, Türkçe ses, silme onayı ve ECU yanıtları donanımda doğrulanmalıdır. Test dalı APK'sı Actions artifact olarak üretilir; yalnızca main dalı imzalı güncelleme yayınlar.

API kaynağı: [OpenAI web search kılavuzu](https://developers.openai.com/api/docs/guides/tools-web-search).

Android Launch X431 yardımcısı. Mevcut imzalı APK güncelleme hattı ve doğrulanmış çevrimdışı Türkçe Vosk modeli korunur.

## Kullanım

- Erişilebilirlik ve mikrofon izinlerini açın. OpenAI API anahtarınızı uygulama ayarlarına kaydedin.
- "Canlı sesli sohbet" seçeneği açıkken bir kez "Hey Asistan" veya "Hey Cudi" deyin. Vosk uyandırmayı yerel olarak algılar; bundan sonra OpenAI Realtime (gpt-realtime-2.1-mini; erişim yoksa gpt-realtime) ses akışı başlar. "Sohbeti bitir" veya "Uyu" bağlantıyı kapatır; 10 dakika hareketsizlikte de kapanır.
- Canlı API kullanılamazsa Vosk ve mevcut yazılı API/TTS yoluna geri dönülür. Ayardaki anahtar kullanıcıya aittir; APK veya kaynak kodda ortak anahtar yoktur. Anahtar Android Keystore ile saklanır. Paylaşımlı/ticari kullanım için ayrı sunucu ve kısa ömürlü oturum anahtarı tercih edilmelidir.
- Launch açma, yerel tanılama, hata okuma ve geri/ana ekran eylemleri sınırlı yerel araçlardır. Otomatik arıza listesi yorum yapılmadan okunur. Hata seçildiğinde temsili fotoğraf/şema ve açıklama gösterilir; gerçek araçtaki konum için marka, model, motor ve uygun servis verileri gerekir.
- Fotoğraf seç veya kamera ile fotoğraf çek menüsünden seçilen görsel OpenAI'ye analiz için gönderilir. Kamera sağlayıcısının döndürdüğü küçük önizleme kullanılır; ayrıntılı inceleme için galeriden yüksek çözünürlükte fotoğraf seçin.
- Canlı ses, seçilen Launch ekran metni ve seçilen fotoğraf dışında veri aktarımı yapılmaz. Canlı ses ve fotoğraf API kullanımı ayrıca ücretlendirilir. Çevrimdışı kalmak için canlı modu kapatın ve API gerektiren soruları kullanmayın.

## 401 hatası

OpenAI sunucusu anahtarı kabul etmiyor. API panelinden yeni proje anahtarı oluşturun, uygulamadaki OpenAI alanına kaydedin (Anthropic alanına değil), ardından ayrı Realtime bağlantı testini çalıştırın. Uygulama bir API anahtarını otomatik olarak yetkilendiremez. Realtime testi mikrofon verisi veya model yanıtı isteği göndermez.

## Doğrulama

GitHub Actions Android derleme, PCM dönüşüm, Vosk dosya doğrulama, ses komutları, OpenAI durumları ve APK imza testlerini çalıştırır. Gerçek Launch tabletinde ilk ses gecikmesi, yankı, söz kesme, ekran akışı ve kamera manuel olarak test edilmelidir.

## v0.8.0 – API sağlayıcıları
- Gemini Live (gemini-live-1): Türkçe canlı ses, doğal söz kesme, ekran araçları; Gemini Flash (gemini-3.8-flash): hata ve fotoğraf analizi.
- Groq (openai/gpt-oss-20b): Vosk mikrofonu + metin yanıtı + yerel Türkçe TTS; native canlı ses/fotoğraf yok.
- OpenAI ve Anthropic korunur. Vosk çevrimdışı komutlar anahtarsız çalışır. Seçilmeyen sağlayıcıya otomatik veri gönderilmez.
- Gemini/Groq anahtarları Android Keystore ile saklanır; canlı ve metin bağlantısı ayrı test edilir. Ücretsiz kota sınırlıdır; ücretli projelerde ücret doğabilir. Kişisel geliştirme/test için kullan; paylaşılan EEA uygulamaları için Google hizmet şartlarını kontrol et.

## v0.8.1
- Yeni Gemini AQ. authorization key biçimi desteklenir.
- Google anahtar doğrulaması, metin ve canlı ses bağlantıları ayrı test edilir. Hata nedeni güvenli biçimde gösterilir.

## v0.9.0
- Ana ekran: hareketli perspektifli göz; sol alt ayar menüsü.
- Sesli yanıt öncelikli; yazılı paneller varsayılan kapalı, istenen görseller korunur.
- Yakın ses enerji filtresi ve gürültülü ortamda uyandırma kelimesi zorunlu mod; konuşmacı kimlik doğrulaması değildir.
- Yerel navigasyon öncelikli, Gemini TTS yedeği ve medya ses çıkışı.

## v0.9.1
- Yerel menü komutunda canlı oturumu koru, gerçek API hata nedenini ayrı kaydet. Geçici model/sunucu hatasında aynı Gemini anahtarıyla sınırlı Flash-Lite yedeği; 401/403/429 tekrar edilmez.
- Launch uygulaması seçimi, ekran erişim testi, okunabilir ekran ve izin durumu ayrımı. Güvenli menüler (canlı veri, hata kodları vb.) internet gerektirmeden eşleştirilir.
- Araca yazan, silen, kodlayan ve aktif test menüleri için güvenlik sınırları korunur.

## v1.0.0
- Ana ekrana geç ve diğer yerel komutlar ortak sınıflandırıcı ile çalışır. Yerel Vosk ve tamamlanmış bulut konuşma dökümleri tekilleştirilir.
- Kurulu uygulamaları tam adla açma, ön plandaki ekran metnini okuma, isteğe bağlı Android 11+ görüntü analizi, canlı veri okuma ve yorumlama.
- Robotik ses rengi, teknik eğitim ve genel sohbet. Korumalı ekranlar veya araca yazan eylemler aşılmaz.

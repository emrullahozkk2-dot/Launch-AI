# Launch AI / Cudi v1.0.0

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

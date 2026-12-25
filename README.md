# Launch AI / Cudi v0.7.1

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

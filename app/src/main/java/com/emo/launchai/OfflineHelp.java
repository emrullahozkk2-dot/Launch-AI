package com.emo.launchai;

/** Small, deterministic local reference; not a generative model or a vehicle-specific service manual. */
final class OfflineHelp {
    static String fault(String code,String label,String family){
        String intro="Çevrimdışı açıklama. "+code+". ";
        String known;
        String base=code.toUpperCase(java.util.Locale.ROOT).replaceFirst("^([PBCU][0-3][0-9A-F]{3})-?00$","$1");
        switch(base){
            case "P0401":known="EGR akışı yetersiz.";break;
            case "P0402":known="EGR akışı fazla.";break;
            case "P0403":known="EGR kontrol devresi arızası.";break;
            case "P0299":known="Turbo veya süperşarj basıncı beklenenden düşük.";break;
            case "P0234":known="Turbo veya süperşarj basıncı beklenenden yüksek.";break;
            case "P2002":known="Partikül filtresi verimi eşik altında, birinci sıra.";break;
            case "P068A":known="Motor kontrol ünitesi besleme rölesi beklenenden erken kapanıyor.";break;
            case "U0140":known="Gövde kontrol modülü ile iletişim kaybı.";break;
            case "U0100":known="Motor kontrol modülü ile iletişim kaybı.";break;
            case "P0300":known="Rastgele veya birden fazla silindirde ateşleme aksaması.";break;
            case "P0301":case "P0302":case "P0303":case "P0304":known=" "+code.charAt(4)+". silindirde ateşleme aksaması algılandı.";break;
            default:known=label==null||label.trim().isEmpty()?"Bu kodun kesin tanımı yerel kaynakta yok.":"Cihazın bildirdiği açıklama: "+label+".";
        }
        String advice;
        switch(family){
            case "EGR":advice="Olası nedenler: kurum birikimi, valf hareket sorunu, elektrik bağlantısı veya sensör verisi. Önce fiş ve tesisatı kontrol et, ardından istenen ve gerçek EGR konumu ile hava kütlesini üretici koşullarında karşılaştır. Arızalı parçayı ölçümle doğrulamadan değiştirme.";break;
            case "Turbo":advice="Olası nedenler: basınç hattı kaçağı, aktüatör kontrolü veya basınç sensörü sorunu. Emme ve basınç hattını kontrol et. İstenen ve ölçülen basıncı aynı çalışma koşulunda, üretici referansıyla karşılaştır. Güç kaybı, yoğun duman veya anormal ses varsa aracı zorlamadan serviste kontrol et.";break;
            case "DPF":advice="Olası nedenler: filtre yükü, diferansiyel basınç sensörü veya hortumları, sıcaklık sensörü sorunu. Önce bağlantıları ve kayıtlı koşulları kontrol et, sonra basınç farkı ve sıcaklıkları üretici referansıyla karşılaştır. Koda bakarak zorunlu rejenerasyon başlatma.";break;
            case "Enjektör":advice="Olası nedenler: enjektör devresi, soket, kablo veya ilgili sürücü devresi. İlgili silindirin bağlantılarını, düzeltme değerlerini ve üretici tanılama verilerini kontrol et. Yüksek basınçlı yakıt sistemini açma; enjektörü değiştirmeden önce arızayı doğrula.";break;
            case "Yağ basıncı":advice="Öncelik yüksek. Yağ seviyesi, basınç şalteri ve tesisat sorunu veya gerçek yağ basıncı problemi olabilir. Kırmızı yağ basıncı uyarısı varsa güvenli yerde motoru durdur. Üretici prosedürüne göre gerçek basınç doğrulanmadan aracı kullanma veya parçayı değiştirme.";break;
            case "Elektrik/iletişim":advice="Olası nedenler besleme, şase, sigorta, soket veya iletişim hattı sorunu olabilir; kod tek başına modülün bozuk olduğunu kanıtlamaz. Önce ilgili modülün besleme ve şase şemasını bul, sonra uygun voltaj ve voltaj düşümü ölçümlerini yap. Tüm modüllerin hata durumlarını ve kayıtlı voltajı karşılaştır. Direksiyon veya fren uyarısı varsa sürüş güvenliğini doğrulamadan aracı kullanma.";break;
            case "ABS":advice="Tekerlek hız sensörü, tesisat, bağlantı veya ilgili mekanik bileşenler olası sebeplerdir. Kod hangi devreyi belirtiyorsa görsel kontrol ve üretici yöntemine göre ölçüm yap. Tekerlek hız verilerini karşılaştır. Fren uyarısı varsa sürüş güvenliğini doğrulamadan aracı kullanma.";break;
            default:advice="Bu kod için kesin neden listesi yerel kaynakta doğrulanmadı. Önce aktif veya geçmiş durumunu ve arıza anı verilerini kaydet, araç ve kontrol ünitesi bilgisine göre servis tanımını doğrula. İlgili devreyi ve canlı verileri servis prosedürüne göre test et. Ölçüm olmadan parça değiştirme veya kod silme.";
        }
        return intro+known+" "+advice+" Tek bir kod kesin teşhis değildir. Araç marka, model, motor ve servis referansı gerekli.";
    }
    static String chat(String question){
        String q=VoiceCommands.fold(question);
        java.util.regex.Matcher m=FaultSession.CODE.matcher(question);
        if(m.find()){String code=m.group(1).toUpperCase(java.util.Locale.ROOT);FaultSession.Fault f=new FaultSession.Fault(code,"");return fault(code,"",f.family());}
        if(q.matches(".*\\b(merhaba|selam|nasilsin|gunaydin|iyi aksamlar)\\b.*"))return "Merhaba, Cudi hazır. Çevrimdışı moddayım. Cihaz komutlarını ve yerel araç bilgilerini kullanabiliriz.";
        if(q.matches(".*\\b(egr|egzoz gaz)\\b.*"))return "EGR sistemi egzoz gazının bir kısmını emme tarafına geri göndererek azot oksit oluşumunu azaltmaya yardımcı olur. Arıza kodunu veya canlı veriyi söyle; kesin değerler için üretici referansı gerekir.";
        if(q.matches(".*\\b(dpf|partikul filtresi)\\b.*"))return "DPF, dizel egzozundaki kurum parçacıklarını tutar. Rejenerasyon biriken kurumu azaltır. Diferansiyel basınç ve sıcaklık bilgileri tanılama için önemlidir.";
        if(q.matches(".*\\b(turbo|turbosarj)\\b.*"))return "Turbo, egzoz gazından aldığı enerji ile emme havasını sıkıştırır. İstenen ve ölçülen basınç, çalışma koşulu ve üretici referansı ile karşılaştırılır.";
        if(q.matches(".*\\b(ne yapabilirsin|yardim|komutlar)\\b.*"))return "Ana ekrana geç, Launch aç, yerel tanılamaya gir, ekranı oku, arıza kodlarını oku veya canlı verileri oku diyebilirsin.";
        return "Çevrimdışı moddayım. Bu soruya güvenilir bir yanıt üretecek yerel bilgi yok. Cihazı yönetebilir, ekranı ve arıza kodlarını okuyabilirim. Ayrıntılı genel sohbet için internet ve çalışan bir yapay zekâ sağlayıcısı gerekir.";
    }
    static String live(String data){
        return "Çevrimdışı canlı veri okuması. "+data.substring(0,Math.min(data.length(),3000))+". Bu değerler yalnızca ekrandaki ölçümlerdir. Araç modeli, motor sıcaklığı, çalışma koşulları ve üretici referansı olmadan normal veya arızalı diye karar veremem.";
    }
}

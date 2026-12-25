package com.emo.launchai;

/** Small, deterministic local reference; not a generative model or a vehicle-specific service manual. */
final class OfflineHelp {
    static String fault(String code,String label,String family){
        String intro="Çevrimdışı açıklama. "+code+". ";
        String known;
        switch(code.toUpperCase(java.util.Locale.ROOT)){
            case "P0401":known="EGR akışı yetersiz.";break;
            case "P0402":known="EGR akışı fazla.";break;
            case "P0403":known="EGR kontrol devresi arızası.";break;
            case "P0299":known="Turbo veya süperşarj basıncı beklenenden düşük.";break;
            case "P0234":known="Turbo veya süperşarj basıncı beklenenden yüksek.";break;
            case "P2002":known="Partikül filtresi verimi eşik altında, birinci sıra.";break;
            case "P0300":known="Rastgele veya birden fazla silindirde ateşleme aksaması.";break;
            case "P0301":case "P0302":case "P0303":case "P0304":known=" "+code.charAt(4)+". silindirde ateşleme aksaması algılandı.";break;
            default:known=label==null||label.trim().isEmpty()?"Bu kodun kesin tanımı yerel kaynakta yok.":"Cihazın bildirdiği açıklama: "+label+".";
        }
        String advice;
        switch(family){
            case "EGR":advice="EGR bağlantıları, tesisat ve ilgili sensör verilerini üretici dokümanına göre kontrol et. İstenen ve gerçek EGR değerlerini kıyasla.";break;
            case "Turbo":advice="Emme ve basınç hattındaki görünür bağlantı sorunlarını kontrol et. İstenen ve ölçülen basıncı aynı çalışma koşulunda karşılaştır.";break;
            case "DPF":advice="Diferansiyel basınç ve sıcaklık sensörü verilerini, üretici koşullarında kontrol et. Koda bakarak zorunlu rejenerasyon başlatma.";break;
            case "Enjektör":advice="İlgili silindirin bağlantılarını ve üretici tanılama verilerini kontrol et. Yüksek basınçlı yakıt sistemini açma.";break;
            default:advice="Arızanın kaydedildiği koşulları ve ilgili canlı verileri kontrol et.";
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

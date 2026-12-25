package com.emo.launchai;

public class NavigationTest {
    static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
    static void eq(String got,String expected){check(got.equals(expected),got+" != "+expected);}
    public static void main(String[] args){
        check(VoiceCommands.localDiagnosis("yerel tanılamaya gir"),"reported command");
        check(NavigationPolicy.matches("yerel tanılamaya gir","Local Diagnosis"),"English Launch label");
        check(NavigationPolicy.matches("yerel tanılamaya girer misin","Local Diagnosis"),"conversational command");
        check(NavigationPolicy.matches("BMW'ye girer misin","BMW"),"conversational brand selection");
        check(NavigationPolicy.matches("yerel tanılamaya gir","Yerel Tanılama"),"Turkish label");
        check(NavigationPolicy.matches("yerel tanılamaya gir","Yerel Tanılama / Local Diagnosis"),"parent and child labels");
        check(NavigationPolicy.matches("BMW'ye gir","BMW"),"Turkish case suffix");
        check(NavigationPolicy.matches("BMW menüsüne gir","BMW"),"menu suffix");
        check(NavigationPolicy.matches("motoru seç","Motor"),"accusative suffix");
        check(NavigationPolicy.matches("canlı verileri aç","Live Data"),"safe menu aliases");
        check(!NavigationPolicy.matches("BMW seç","BMW Motorrad"),"no fuzzy wrong brand");
        check(!NavigationPolicy.matches("hata kodlarını aç","Clear Fault Codes"),"never match clearing");
        check(!NavigationPolicy.allowed("evet tuşuna bas","Yes","Erase all fault codes?"),"no generic write confirmation");
        check(NavigationPolicy.allowed("BMW seç","BMW","Clear codes / BMW / Mercedes"),"unrelated dangerous button does not block explicit safe label");
        check(VoiceCommands.explicitNavigation("yerel tanılama tuşuna bas"),"press intent");
        check(VoiceCommands.explicitNavigation("BMW butonuna dokun"),"tap intent");
        check(!VoiceCommands.explicitNavigation("bu düğme nedir"),"question is not navigation");
        check(NavigationPolicy.ordinal("ikinci düğmeye bas")==1,"spoken ordinal");
        check(NavigationPolicy.ordinal("2 numaralı tuşa bas")==1,"numbered option");
        check(NavigationPolicy.steps("Launch aç ve yerel tanılamaya gir ve BMW seç").length==3,"ordered chain");
        check(NavigationPolicy.steps("hata kodlarını oku ve yorumla").length==1,"analysis is not a click chain");
        CommandGate gate=new CommandGate();
        check(CommandGate.deviceIntent("Hey Cudi yerel tanılamaya gir"),"OpenAI local-first routing");
        check(!CommandGate.deviceIntent("Bugün nasılsın"),"normal questions still reach live voice");
        check(gate.accept("yerel tanılamaya gir","tool",10000),"tool actually starts action");
        check(!gate.accept("yerel tanılamayı aç","cloud",10500),"cloud duplicate");
        check(!gate.accept("yerel tanılamaya gir","vosk",11000),"Vosk duplicate");
        check(gate.accept("yerel tanılamaya gir","tool",11500),"intentional same-source repeat");
        check(gate.accept("yerel tanılamaya gir","cloud",16000),"new instruction after delay");
        check(gate.accept("Chrome aç","vosk",17000),"app command");
        check(gate.accept("YouTube aç","cloud",17500),"different app is not duplicate");
        check(OpenAIStatus.fallbackEligible(404),"bounded model fallback");
        check(!OpenAIStatus.fallbackEligible(401)&&!OpenAIStatus.fallbackEligible(429),"no key/quota retries");
        eq(VoiceCommands.localAction("asistanı güncelle"),"update_app");
        eq(VoiceCommands.localAction("ekran kontrolünü başlat"),"start_screen");
        eq(VoiceCommands.localAction("aşağı kaydır"),"scroll");
        System.out.println("PASS: Launch navigation, label aliases, disambiguation, command deduplication and API-independent routes");
    }
}

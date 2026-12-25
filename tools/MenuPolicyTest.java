package com.emo.launchai;
public class MenuPolicyTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(MenuPolicy.matches("canlı verileri aç","Live Data"));
        check(MenuPolicy.matches("hata kodlarını aç","Hata kodları"));
        check(MenuPolicy.matches("ariza kodlarini aç","Fault Codes"));
        check(MenuPolicy.matches("ECU bilgisi aç","ECU Information"));
        check(!MenuPolicy.blocked("Hata kodları"));
        check(!MenuPolicy.blocked("Silindir basıncı"));
        check(MenuPolicy.blocked("Hata kodlarını sil"));
        check(MenuPolicy.blocked("ECU kodlama"));
        check(MenuPolicy.blocked("Aktif test"));
        check(!MenuPolicy.matches("hata kodlarını aç","Hata kodlarını sil"));
        check(ProviderStatus.fallbackEligible(503));check(ProviderStatus.fallbackEligible(404));
        check(!ProviderStatus.fallbackEligible(401));check(!ProviderStatus.fallbackEligible(403));check(!ProviderStatus.fallbackEligible(429));
        System.out.println("PASS: safe read-only menus, dangerous actions blocked, bounded model fallback");
    }
}

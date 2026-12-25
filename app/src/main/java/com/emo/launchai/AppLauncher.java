package com.emo.launchai;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Launch only explicitly named installed applications, never arbitrary shell commands. */
final class AppLauncher {
    static String alias(String t){
        String f=VoiceCommands.fold(t);
        if(f.matches("google krom|krom|chrome|google chrome"))return "chrome";
        if(f.matches("yutub|youtube|you tube"))return "youtube";
        if(f.matches("vatsap|whatsapp|whats app"))return "whatsapp";
        if(f.matches("ayarlar|settings|impostazioni|eins tellungen|einstellungen"))return "settings";
        if(f.matches("kamera|camera|fotograf makinesi"))return "camera";
        if(f.matches("galeri|gallery|fotograflar|photos"))return "gallery";
        if(f.matches("hesap makinesi|calculator|calcolatrice"))return "calculator";
        if(f.matches("tarayici|browser|internet"))return "browser";
        return f;
    }
    static String open(Context c,String target){
        String wanted=alias(target);
        if(wanted.isEmpty())return "Hangi uygulamayı açmamı istiyorsun?";
        if(wanted.equals("settings")){
            try{Intent i=new Intent(android.provider.Settings.ACTION_SETTINGS);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(i);return "Ayarlar açılıyor.";}catch(Exception e){return "Ayarlar açılamadı.";}
        }
        PackageManager pm=c.getPackageManager();
        Intent q=new Intent(Intent.ACTION_MAIN);q.addCategory(Intent.CATEGORY_LAUNCHER);
        LinkedHashMap<String,ResolveInfo> exact=new LinkedHashMap<>();
        for(ResolveInfo a:pm.queryIntentActivities(q,0)){
            String label=String.valueOf(a.loadLabel(pm)),pkg=a.activityInfo.packageName;
            if(alias(label).equals(wanted)||VoiceCommands.fold(pkg).equals(wanted))exact.put(pkg,a);
        }
        if(exact.size()!=1)return exact.isEmpty()?"Bu isimde kurulu bir uygulama bulamadım. Uygulamanın tam adını söyle.":"Bu isimde birden fazla uygulama var. Tam adını söyle.";
        ResolveInfo a=exact.values().iterator().next();
        Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_LAUNCHER);i.setClassName(a.activityInfo.packageName,a.activityInfo.name);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try{c.startActivity(i);return a.loadLabel(pm)+" açılıyor.";}catch(Exception e){return "Uygulama Android tarafından açılamadı.";}
    }
}

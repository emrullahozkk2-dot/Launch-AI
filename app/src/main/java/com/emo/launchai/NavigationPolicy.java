package com.emo.launchai;

import java.util.*;

/** Local, deterministic label matching. Never relies on a model-generated coordinate. */
final class NavigationPolicy {
    static String target(String command){
        String s=VoiceCommands.fold(command).replaceFirst("^(?:lutfen |cudi |asistan |bana )","");
        s=s.replaceFirst("^(?:ac|gir|sec|tikla|dokun|bas) +","");
        s=s.replaceFirst(" +(?:acar misin|girer misin|secer misin|tiklar misin|basar misin|ac|gir|sec|tikla|dokun|bas|git|gec|girelim|acalim|goster)(?: lutfen)?$","");
        s=s.replaceFirst(" +(?:menusune|menusunu|menusu|menuye|menuden|butonuna|butonunu|butonu|dugmesine|dugmesini|dugmesi|tusuna|tusunu|tusu|uygulamasina)$","");
        return s.replaceFirst(" +(?:ye|ya|yi|yu|yeye|e|a)$","").trim();
    }
    static String key(String command){
        if(VoiceCommands.localDiagnosis(command)||VoiceCommands.localLabel(command))return "local_diagnosis";
        String family=MenuPolicy.safeFamily(command);return family.isEmpty()?target(command):family;
    }
    static boolean matches(String command,String label){
        if(MenuPolicy.blocked(command)||MenuPolicy.blocked(label))return false;
        if(label.contains(" / ")){for(String part:label.split(" / "))if(matches(command,part))return true;}
        String wanted=key(command),actual=key(label);
        if(wanted.isEmpty()||actual.isEmpty())return false;
        if(wanted.equals(actual))return true;
        for(String suffix:new String[]{"a","e","ya","ye","i","u","yi","yu","ina","ine","una","une","ni","nu"})if(wanted.equals(actual+suffix))return true;
        return false;
    }
    static boolean allowed(String command,String label,String screen){
        if(MenuPolicy.blocked(command)||MenuPolicy.blocked(label))return false;
        String t=VoiceCommands.fold(label);
        // A generic Yes/Continue must never confirm an unknown write or delete operation.
        return !t.matches("evet|yes|ok|tamam|devam|continue|onayla|confirm|baslat|start")||!MenuPolicy.blocked(screen);
    }
    static int ordinal(String raw){
        String s=target(raw).replaceFirst(" +(?:tusa|dugmeye|butona)$","").replaceFirst(" +(?:numarali|numara|siradaki)$","");
        String[] words={"birinci","ikinci","ucuncu","dorduncu","besinci","altinci","yedinci","sekizinci","dokuzuncu","onuncu"};
        for(int i=0;i<words.length;i++)if(s.equals(words[i]))return i;
        try{int n=Integer.parseInt(s);return n>=1&&n<=80?n-1:-1;}catch(Exception e){return -1;}
    }
    static String[] steps(String raw){
        if(!VoiceCommands.explicitNavigation(raw))return new String[]{raw};
        String[] split=raw.split("(?iu)\\s+(?:ve sonra|ve ardından|sonra|ardından|ve)\\s+|\\s*;\\s*");
        if(split.length>6)return new String[]{raw};
        for(String s:split)if(!VoiceCommands.explicitNavigation(s))return new String[]{raw};
        return split;
    }
}

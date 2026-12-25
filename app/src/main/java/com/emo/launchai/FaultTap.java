package com.emo.launchai;

import java.util.*;
import java.util.regex.*;

/** Resolve only the code on a tapped row, never the first code of an ambiguous list. */
final class FaultTap {
    private static final Pattern LEGACY = Pattern.compile("^\\s*(\\d{5})(?!\\d)(?:\\s*[-:–—]\\s*|\\s+)?(.*)$");
    static boolean heading(String text) {
        return VoiceCommands.fold(text).matches("(?s).*\\b(ari[sz]a kod(?:u|lari)?|hata kod(?:u|lari)?|hata hafizasi|dtcs?|fault codes?|trouble codes?|codici guasto|codici errore|fehlercodes?|fehlerspeicher|read fault|read codes)\\b.*");
    }
    static boolean action(String text) {
        return VoiceCommands.fold(text).matches("(?s)^\\s*(sil|hatalari sil|ariza kodlarini sil|clear|erase|delete|reset|back|geri|report|rapor|read fault|read codes|hata kodlarini oku|ariza kodlarini oku|print|yazdir|search|ara|google|kodla|programla|cancella|loschen)(?:\\s|$).*");
    }
    static List<FaultSession.Fault> available(String text) {
        List<FaultSession.Fault> standard=FaultSession.parse(text,true);
        LinkedHashMap<String,FaultSession.Fault> result=new LinkedHashMap<>();
        for(FaultSession.Fault f:standard)result.put(f.code,f);
        if(heading(text)){
            String[] lines=text.split("\\s*\\|\\s*|\\r?\\n");
            for(int i=0;i<lines.length;i++){
                Matcher m=LEGACY.matcher(lines[i].trim());
                if(!m.matches())continue;
                String label=m.group(2).trim();
                if(label.isEmpty()&&i+1<lines.length)label=lines[i+1].trim();
                // Numeric manufacturer codes require an actual diagnostic description.
                if(label.length()<4||label.length()>180||!label.matches("(?s).*\\p{L}.*")||
                    action(label)||heading(label)||FaultSession.CODE.matcher(label).find()||
                    VoiceCommands.fold(label).matches("(?s).*\\b(km|rpm|kilometre|mileage|odometer|vin|version|voltage reading)\\b.*"))continue;
                result.putIfAbsent(m.group(1),new FaultSession.Fault(m.group(1),label));
            }
        }
        return new ArrayList<>(result.values());
    }
    static FaultSession.Fault choose(String row,String screen,List<FaultSession.Fault> prior) {
        if(row==null||row.trim().isEmpty()||action(row))return null;
        List<FaultSession.Fault> visible=available(screen);
        List<FaultSession.Fault> candidates=FaultSession.parse(row,true);
        Set<String> numeric=new LinkedHashSet<>();
        for(String part:row.split("\\s*\\|\\s*|\\r?\\n")){
            Matcher legacy=LEGACY.matcher(part.trim());
            if(!legacy.matches())continue;
            String code=legacy.group(1);
            for(FaultSession.Fault f:visible)if(code.equals(f.code))numeric.add(code);
            for(FaultSession.Fault f:prior)if(code.equals(f.code))numeric.add(code);
        }
        if(candidates.size()+numeric.size()>1)return null;
        if(candidates.size()==1){
            FaultSession.Fault picked=candidates.get(0);
            if(!picked.label.isEmpty())return picked;
            for(FaultSession.Fault f:visible)if(f.code.equals(picked.code)&&!f.label.isEmpty())return f;
            for(FaultSession.Fault f:prior)if(f.code.equals(picked.code)&&!f.label.isEmpty())return f;
            return picked;
        }
        Matcher m=LEGACY.matcher(row.trim());
        if(m.matches()){
            for(FaultSession.Fault f:visible)if(f.code.equals(m.group(1)))return f;
            if(heading(screen))for(FaultSession.Fault f:prior)if(f.code.equals(m.group(1)))return f;
        }
        // Some Launch rows expose only their description as the clicked child.
        String folded=VoiceCommands.fold(row);
        FaultSession.Fault match=null;
        if(folded.length()<5)return null;
        for(FaultSession.Fault f:visible){
            if(!f.label.isEmpty()&&folded.equals(VoiceCommands.fold(f.label))){
                if(match!=null&&!match.code.equals(f.code))return null;
                match=f;
            }
        }
        return match;
    }
    static boolean detailHeading(String text){return VoiceCommands.fold(text).matches("(?s).*\\b(fault detail[s]?|dtc detail[s]?|freeze frame|ariza detay\\w*|hata detay\\w*|ariza an[i]? verileri|dettagli guasto|dati congelati|fehlerdetails|umgebungsdaten)\\b.*");}
    static FaultSession.Fault detail(String before,String after) {
        List<FaultSession.Fault> old=available(before), now=available(after);
        if(old.size()<2||now.size()!=1)return null;
        FaultSession.Fault selected=now.get(0);
        for(FaultSession.Fault f:old)if(f.code.equals(selected.code))
            return selected.label.isEmpty()?f:selected;
        return null;
    }
    static String context(String screen){
        StringBuilder out=new StringBuilder();
        for(String row:screen.split("\\s*\\|\\s*|\\r?\\n")){
            if(row.length()>100||!row.matches("(?s).*[:=].*")||!VoiceCommands.fold(row.split("[:=]",2)[0]).matches("marka|model|motor kodu|motor tipi|vehicle model|vehicle make|engine code|engine type|ecu|control unit|marca|modello|codice motore|fahrzeugmodell|motorcode"))continue;
            String value=row.replaceAll("(?i)\\b[A-HJ-NPR-Z0-9]{17}\\b","[VIN gizlendi]");
            if(out.length()+value.length()>450)break;
            out.append(value).append("\\n");
        }
        return out.toString();
    }
    static boolean duplicate(String last,String current,long elapsed){return last.equals(current)&&elapsed>=0&&elapsed<650;}
}

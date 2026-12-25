package com.emo.launchai;

import java.util.*;
import java.util.regex.*;

/** Screen text only; never invents or changes a fault code. */
final class FaultSession {
    static final Pattern CODE=Pattern.compile("(?i)(?<![A-Z0-9])([PBCU][0-3][0-9A-F]{3}(?:-?[0-9A-F]{2})?)(?![A-Z0-9])");
    static final class Fault {
        final String code,label;
        Fault(String code,String label){this.code=code;this.label=label;}
        String line(){return code+(label.isEmpty()?"":" — "+label);}
        String family(){
            String f=VoiceCommands.fold(label);
            if(f.matches(".*\\b(yag basinc\\w*|oil pressure|pressione olio|oldruck)\\b.*"))return "Yağ basıncı";
            if(code.matches("U[0-3].*|P068A.*")||f.matches(".*\\b(terminal 30|besleme voltaji|besleme gerilimi|supply voltage|power supply|alimentazione|versorgungsspannung|communication|iletisim|comunicazione)\\b.*"))return "Elektrik/iletişim";
            if(code.matches("P04(?:0[0-9A-F]|8[7-9]|9[0-9A-F]).*")||f.matches(".*\\b(egr|egzoz gaz|exhaust gas recirculation|ricircolo)\\b.*"))return "EGR";
            if(code.matches("P(?:200[23]|242F|244[AB]|245[2-6]|246[3C]).*")||f.matches(".*\\b(dpf|partikul|particulate|fap)\\b.*"))return "DPF";
            if(code.matches("P02(?:3[4-9A-F]|99).*")||f.matches(".*\\b(turbo|boost|sarj basinci)\\b.*"))return "Turbo";
            if(code.matches("P02(?:0[0-9A-F]|1[0-3]).*")||f.matches(".*\\b(enjektor|injector|enjeksiyon|iniettore)\\b.*"))return "Enjektör";
            if(f.matches(".*\\b(abs|wheel speed|tekerlek hiz)\\b.*"))return "ABS";
            return "Genel";
        }
    }
    static List<Fault> parse(String text,boolean explicit){
        String folded=VoiceCommands.fold(text);
        boolean heading=folded.matches(".*\\b(ari[sz]a kod(?:u|lari)?|hata kod(?:u|lari)?|dtc|fault codes?|trouble codes?|codici guasto|codici errore|fehlercodes?|fehlercode|read fault|read codes)\\b.*");
        String[] parts=text.split("\\s*\\|\\s*|\\r?\\n");
        LinkedHashMap<String,Fault> found=new LinkedHashMap<>();
        for(int i=0;i<parts.length;i++){
            String row=parts[i].trim(); Matcher m=CODE.matcher(row);
            while(m.find()){
                String code=m.group(1).toUpperCase(Locale.ROOT);
                String label=row.substring(m.end()).replaceFirst("^[\\s:;–—-]+","").trim();
                Matcher next=CODE.matcher(label);if(next.find())label=label.substring(0,next.start()).trim();
                if(label.isEmpty()&&i+1<parts.length){
                    String candidate=parts[i+1].trim();String f=VoiceCommands.fold(candidate);
                    if(!CODE.matcher(candidate).find()&&candidate.length()>=5&&candidate.length()<=150&&
                        !f.matches(".*\\b(sil|clear|delete|geri|back|read codes|oku|dtc|hata kod|ari[sz]a kod|report|rapor)\\b.*"))label=candidate;
                }
                if(label.length()>160)label=label.substring(0,160);
                if(!found.containsKey(code)||found.get(code).label.isEmpty())found.put(code,new Fault(code,label));
            }
        }
        if(!explicit&&!heading&&found.size()<2)return Collections.emptyList();
        return new ArrayList<>(found.values());
    }
    static String signature(List<Fault> faults){
        ArrayList<String> codes=new ArrayList<>();for(Fault f:faults)codes.add(f.code);
        Collections.sort(codes);return String.join(",",codes);
    }
    static String readout(List<Fault> faults){
        StringBuilder b=new StringBuilder("Ekranda "+faults.size()+" hata kodu var. ");
        for(int i=0;i<faults.size();i++)b.append(i+1).append(". ").append(faults.get(i).line()).append(". ");
        return b.append("Hangi hata ile ilgili bilgi ya da işlem yapmak istersiniz?").toString();
    }
    static boolean readRequest(String raw){
        return VoiceCommands.fold(raw).matches(".*\\b(hatalari oku|hata kodlarini oku|ariza kodlarini oku|hatalari listele|hata listesi|kodlari oku|hatalari tekrar oku)\\b.*");
    }
    static List<Fault> select(List<Fault> faults,String raw){
        String t=VoiceCommands.fold(raw);
        String digits=t;
        String[] tr={"sifir","bir","iki","uc","dort","bes","alti","yedi","sekiz","dokuz"};
        for(int i=0;i<tr.length;i++)digits=digits.replaceAll("\\b"+tr[i]+"\\b",Integer.toString(i));
        String compact=digits.replace(" ","").toUpperCase(Locale.ROOT);
        ArrayList<Fault> result=new ArrayList<>();
        for(Fault f:faults)if(compact.contains(f.code.replace("-","")))result.add(f);
        if(!result.isEmpty())return result;
        String[] ord={"birinci","ikinci","ucuncu","dorduncu","besinci","altinci","yedinci","sekizinci","dokuzuncu","onuncu"};
        for(int i=0;i<Math.min(ord.length,faults.size());i++)if(t.matches(".*\\b("+ord[i]+"|"+(i+1)+"(?: numara| hata))\\b.*")||t.equals(""+(i+1))){result.add(faults.get(i));return result;}
        if(t.matches(".*\\b(egr|e ge re|e ger|eg r|egzoz gazi)\\b.*"))t="egr";
        else if(t.matches(".*\\b(dpf|de pe fe|partikul)\\b.*"))t="dpf";
        else if(t.matches(".*\\b(turbo|enjektor|abs)\\b.*")){for(String word:new String[]{"turbo","enjektor","abs"})if(t.contains(word)){t=word;break;}}
        for(Fault f:faults)if(!f.family().equals("Genel")&&t.equals(VoiceCommands.fold(f.family())))result.add(f);
        return result;
    }
}

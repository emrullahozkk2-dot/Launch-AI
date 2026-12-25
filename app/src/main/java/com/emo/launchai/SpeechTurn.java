package com.emo.launchai;
import java.util.*;
/** Conservative echo gate: AEC is primary; text comparison prevents most self-trigger loops. */
final class SpeechTurn {
    static boolean interrupt(String heard,String speaking){
        String h=VoiceCommands.fold(heard), s=VoiceCommands.fold(speaking);
        if(h.isEmpty())return false;
        if(s.isEmpty())return true;
        if((" "+s+" ").contains(" "+h+" "))return false;
        String[] words=h.split(" "); Set<String> spoken=new HashSet<>(Arrays.asList(s.split(" ")));
        int novel=0;for(String word:words)if(!spoken.contains(word))novel++;
        if(VoiceCommands.sleepCommand(h)||h.matches(".*\\b(bir dakika|dur bi|dinle|bekle|sus|yeter|interrupt)\\b.*"))return novel>0;
        if(words.length==1)return (h.length()>=4||h.matches("egr|dpf|abs"))&&novel>0;
        return novel>=1&&novel*2>=words.length;
    }
}

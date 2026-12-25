package com.emo.launchai;

/** Deduplicate one spoken instruction observed by Vosk, cloud transcription and tool calls. */
final class CommandGate {
    static boolean deviceIntent(String raw){String rest=VoiceCommands.afterWake(raw);return !identity(rest==null?raw:rest).isEmpty();}
    private String previous="",source="";private long time=-10000;
    static String identity(String command){
        String action=VoiceCommands.localAction(command);
        if(action.equals("open_app"))return action+":"+VoiceCommands.appTarget(command);
        if(action.equals("web_research"))return action+":"+VoiceCommands.fold(command);
        if(!action.isEmpty())return action;
        return VoiceCommands.explicitNavigation(command)?"navigate:"+NavigationPolicy.key(command):"";
    }
    boolean accept(String command,String origin,long now){
        String id=identity(command);if(id.isEmpty())return true;
        if(id.equals(previous)&&!origin.equals(source)&&now-time>=0&&now-time<3500)return false;
        previous=id;source=origin;time=now;return true;
    }
}

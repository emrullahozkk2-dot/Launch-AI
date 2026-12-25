package com.emo.launchai;
public class RealtimeStatusTest {
    public static void main(String[] args){
        check(RealtimeStatus.describe(401,"","").startsWith("RT-401"));
        check(RealtimeStatus.describe(0,"invalid_api_key","").startsWith("RT-401"));
        check(RealtimeStatus.describe(0,"insufficient_quota","").startsWith("RT-429"));
        check(RealtimeStatus.modelUnavailable(404,""));
        check(!RealtimeStatus.modelUnavailable(401,"invalid_api_key"));
        check(RealtimeStatus.configurationError("unknown_parameter","session.audio.output.speed"));
        check(!RealtimeStatus.describe(400,"sk-secret-123456","sk-secret").contains("sk-secret"));
        check(OpenAIStatus.normalizeKey("Bearer sk-proj-abc\n123456789012345").equals("sk-proj-abc123456789012345"));
        check(OpenAIStatus.plausibleKey("sk-proj-abc123456789012345"));
        check(!OpenAIStatus.plausibleKey("sk-ant-12345678901234567890"));
        byte[] sample=new byte[480];check(new PlaybackPcm(48000).convert(sample).length==960);
        check(new PlaybackPcm(16000).convert(sample).length==320);
        check(new PlaybackPcm(44100).convert(sample).length==882);
        check(PlaybackPcm.milliseconds(48000,48000)==1000);
        System.out.println("PASS: safe Realtime status, credential format, and playback rates");
    }
    private static void check(boolean v){if(!v)throw new AssertionError();}
}

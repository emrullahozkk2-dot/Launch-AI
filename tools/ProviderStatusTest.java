package com.emo.launchai;
public class ProviderStatusTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(ProviderStatus.validKey("gemini","AIza"+"012345678901234567890123456789012345"));
        check(!ProviderStatus.validKey("gemini","sk-proj-01234567890123456789"));
        check(!ProviderStatus.validKey("gemini","gsk_012345678901234567890"));
        check(ProviderStatus.validKey("groq","gsk_012345678901234567890"));
        check(ProviderStatus.error("gemini",429).contains("kota"));
        check(ProviderStatus.error("gemini",403).contains("yetkisiz"));
        byte[] pcm=ProviderStatus.pcm16(new short[]{0x1234,-2},2);
        check(pcm.length==4&&pcm[0]==0x34&&pcm[1]==0x12&&pcm[2]==(byte)0xfe&&pcm[3]==(byte)0xff);
        System.out.println("PASS: provider key separation, quota errors and Gemini 16 kHz PCM");
    }
}

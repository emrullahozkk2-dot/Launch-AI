package com.emo.launchai;
/** Near-field energy gate; not speaker identification. Separate from cloud VAD. */
final class VoiceGate {
    private double floor=100;
    private int hold;
    volatile float level;
    boolean allow(short[] pcm,int n,boolean strict){

        double power=0;for(int i=0;i<n;i++)power+=(double)pcm[i]*pcm[i];
        double rms=Math.sqrt(power/Math.max(1,n));
        level=(float)Math.min(1,rms/2500);
        if(!strict)return true;
        double threshold=Math.max(280,Math.min(1800,floor*2.7));
        if(rms>threshold){hold=8;return true;}
        if(hold>0){hold--;return true;}
        floor=Math.max(35,Math.min(650,floor*0.97+rms*0.03));
        return false;
    }
}

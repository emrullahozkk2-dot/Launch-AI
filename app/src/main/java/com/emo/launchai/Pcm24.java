package com.emo.launchai;

/** 16 kHz microphone -> 24 kHz mono signed little-endian PCM. */
final class Pcm24 {
    private int phase;
    byte[] convert(short[] pcm,int n) {
        byte[] out=new byte[(n*3+2)*2/2]; int pos=0;
        for(int i=0;i<n;i++){
            int copies=phase==0?1:2;phase^=1;
            for(int j=0;j<copies;j++){out[pos++]=(byte)pcm[i];out[pos++]=(byte)(pcm[i]>>8);}
        }
        return java.util.Arrays.copyOf(out,pos);
    }
}

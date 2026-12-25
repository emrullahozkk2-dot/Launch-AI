package com.emo.launchai;

/** Convert mono 24 kHz PCM to a device's supported output rate, preserving duration. */
final class PlaybackPcm {
    private final int rate;
    private int phase;
    PlaybackPcm(int rate){if(rate<8000||rate>96000)throw new IllegalArgumentException();this.rate=rate;}
    byte[] convert(byte[] input){
        if(rate==24000)return input;
        byte[] out=new byte[((input.length/2*rate+23999)/24000)*2+2];
        int pos=0;
        for(int i=0;i+1<input.length;i+=2){
            phase+=rate;
            while(phase>=24000){out[pos++]=input[i];out[pos++]=input[i+1];phase-=24000;}
        }
        return java.util.Arrays.copyOf(out,pos);
    }
    static int milliseconds(int frames,int rate){return (int)Math.max(0,frames*1000L/rate);}
}

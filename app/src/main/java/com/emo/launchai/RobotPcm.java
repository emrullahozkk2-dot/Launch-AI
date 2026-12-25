package com.emo.launchai;
/** Gentle metallic coloration for spoken PCM, preserving intelligibility and volume. */
final class RobotPcm {
    private double phase;
    byte[] apply(byte[] data){
        for(int i=0;i+1<data.length;i+=2){
            int s=(short)((data[i]&255)|(data[i+1]<<8));
            double gain=.80+.20*Math.sin(phase);
            int v=(int)(s*gain);data[i]=(byte)v;data[i+1]=(byte)(v>>8);
            phase+=2*Math.PI*62/24000;if(phase>=2*Math.PI)phase-=2*Math.PI;
        }
        return data;
    }
}

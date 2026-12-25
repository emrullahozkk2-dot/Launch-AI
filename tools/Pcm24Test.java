package com.emo.launchai;
public class Pcm24Test {
 public static void main(String[] args) {
   Pcm24 p=new Pcm24();
   byte[] a=p.convert(new short[]{0x1234,-2},2);
   if(a.length!=6||a[0]!=0x34||a[1]!=0x12||a[2]!=(byte)0xfe||a[3]!=(byte)0xff||a[4]!=(byte)0xfe)throw new AssertionError("PCM");
   if(p.convert(new short[640],640).length!=1920)throw new AssertionError("40ms");
   if(p.convert(new short[1],1).length+p.convert(new short[1],1).length!=6)throw new AssertionError("phase");
   System.out.println("PCM24 tests passed");
 }
}

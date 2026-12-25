package com.emo.launchai;
import java.io.*;
import java.nio.file.*;
public class ReleaseSignatureTest {
    public static void main(String[] args) throws Exception {
        File apk=new File(args[0]);
        ReleaseSignature.verify(apk);
        if(ReleaseSignature.trusted(new byte[]{1,2,3}))throw new AssertionError("Wrong certificate accepted");
        File tampered=File.createTempFile("launch-tampered", ".apk");
        try{
            Files.copy(apk.toPath(),tampered.toPath(),StandardCopyOption.REPLACE_EXISTING);
            try(RandomAccessFile r=new RandomAccessFile(tampered,"rw")){
                r.seek(4096);
                int old=r.read();r.seek(4096);r.write(old^1);
            }
            boolean rejected=false;
            try{ReleaseSignature.verify(tampered);}catch(Exception e){rejected=true;}
            if(!rejected)throw new AssertionError("Tampered APK accepted");
        }finally{tampered.delete();}
        System.out.println("PASS: official APK signature verified, wrong certificate and changed APK rejected");
    }
}

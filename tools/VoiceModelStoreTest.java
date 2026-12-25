package com.emo.launchai;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
public class VoiceModelStoreTest {
    static void require(boolean valid,String msg){if(!valid)throw new AssertionError(msg);}
    static void test(VoiceModelStore.Assets assets) throws Exception {
        File work=Files.createTempDirectory("vosk-v54-test").toFile();
        try{
            List<VoiceModelStore.Entry> entries=VoiceModelStore.manifest(assets);
            File stage=new File(work,"stage");stage.mkdirs();
            VoiceModelStore.copy(assets,stage,entries,()->{},(a,b,c)->{});
            require(VoiceModelStore.verified(stage,entries,()->{}),"actual model verification failed");
            File target=new File(work,"installed");VoiceModelStore.install(stage,target);
            require(VoiceModelStore.verified(target,entries,()->{}),"installed model verification failed");
            File f=new File(target,"mfcc.conf");
            try(RandomAccessFile r=new RandomAccessFile(f,"rw")){r.seek(0);r.write(0);}
            require(!VoiceModelStore.verified(target,entries,()->{}),"same-size corrupt file accepted");
            stage.mkdirs();
            VoiceModelStore.copy(assets,stage,entries,()->{},(a,b,c)->{});
            VoiceModelStore.install(stage,target);
            require(VoiceModelStore.verified(target,entries,()->{}),"repair failed");
            System.out.println("PASS: all 13 model files, installation, corruption detection and repair");
        }finally{VoiceModelStore.deleteTree(work);}
    }
    public static void main(String[] args)throws Exception{
        File src=new File(args[0]);
        if(src.isDirectory())test(path->new FileInputStream(new File(src,path)));
        else try(ZipFile zip=new ZipFile(src)){
            test(path->{java.util.zip.ZipEntry e=zip.getEntry("assets/"+path);if(e==null)throw new FileNotFoundException(path);return zip.getInputStream(e);});
        }
    }
}

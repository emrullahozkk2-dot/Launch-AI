package com.emo.launchai;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Copy and verify the exact original Vosk Turkish files, without device-side ZIP handling. */
final class VoiceModelStore {
    static final String ASSET_DIR = "vosk/model-tr/";
    static final String MANIFEST = "vosk/model-manifest.txt";
    static final String MANIFEST_SHA = "d046faea55f00ef245e4e124eb8fcfe9d1203b55f796e0fc9d4216ced1059550";
    static final long MODEL_BYTES = 58767995L;
    interface Check { void run() throws IOException; }
    interface Assets { InputStream open(String path) throws IOException; }
    interface Progress { void file(int done, int total, String name); }

    static final class Entry {
        final String path, sha;
        final long size;
        Entry(String path, String sha, long size) { this.path=path; this.sha=sha; this.size=size; }
    }
    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static String hex(byte[] b) {
        StringBuilder s=new StringBuilder(b.length*2);
        for(byte v:b){s.append(Character.forDigit((v & 255) >>> 4,16));s.append(Character.forDigit(v & 15,16));}
        return s.toString();
    }
    static List<Entry> manifest(Assets assets) throws IOException {
        byte[] raw;
        try(InputStream in=assets.open(MANIFEST);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>8192)throw new IOException("V54-M01: model listesi çok büyük");out.write(buf,0,n);}
            raw=out.toByteArray();
        }
        if(!MANIFEST_SHA.equals(hex(sha256().digest(raw))))throw new IOException("V54-M02: APK model listesi uyuşmuyor");
        List<Entry> entries=new ArrayList<>();long bytes=0;
        for(String line:new String(raw,StandardCharsets.UTF_8).split("\n")){
            String[] p=line.split(" ",3);
            if(p.length!=3||!p[0].matches("[0-9a-f]{64}")||!p[2].matches("[A-Za-z0-9_./-]+")||p[2].contains("..")||p[2].startsWith("/"))
                throw new IOException("V54-M03: model listesi hatalı");
            long size=Long.parseLong(p[1]);bytes+=size;
            entries.add(new Entry(p[2],p[0],size));
        }
        if(entries.size()!=13||bytes!=MODEL_BYTES)throw new IOException("V54-M04: model dosya sayısı veya boyutu uyuşmuyor");
        return entries;
    }
    private static void transfer(InputStream in,OutputStream out,Entry e,Check check) throws IOException {
        MessageDigest hash=sha256();byte[] buf=new byte[65536];long got=0;int n;
        while((n=in.read(buf))!=-1){
            check.run();got+=n;
            if(got>e.size)throw new IOException("V54-F01: boyut fazla: "+e.path);
            hash.update(buf,0,n);if(out!=null)out.write(buf,0,n);
        }
        if(got!=e.size)throw new IOException("V54-F02: eksik dosya: "+e.path+" ("+got+"/"+e.size+")");
        if(!e.sha.equals(hex(hash.digest())))throw new IOException("V54-F03: dosya doğrulaması: "+e.path);
    }
    static boolean verified(File root,List<Entry> entries,Check check) throws IOException {
        for(Entry e:entries){
            check.run();File f=new File(root,e.path);
            if(!f.isFile()||f.length()!=e.size)return false;
            try(InputStream in=new FileInputStream(f)){transfer(in,null,e,check);}
            catch(IOException bad){check.run();return false;}
        }
        return true;
    }
    static void copy(Assets assets,File root,List<Entry> entries,Check check,Progress progress) throws IOException {
        int done=0;
        for(Entry e:entries){
            check.run();File f=new File(root,e.path);File parent=f.getParentFile();
            if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("V54-F04: klasör açılamadı: "+e.path);
            try(InputStream in=assets.open(ASSET_DIR+e.path);OutputStream out=new FileOutputStream(f)){
                transfer(in,out,e,check);
            } catch(IOException bad){throw new IOException("V54-F05: "+e.path+": "+bad.getMessage(),bad);}
            progress.file(++done,entries.size(),e.path);
        }
    }
    static void install(File source,File target) throws IOException {
        File backup=new File(target.getParentFile(),target.getName()+".old");
        deleteTree(backup);
        if(target.exists()&&!target.renameTo(backup))throw new IOException("V54-I01: eski model taşınamadı");
        if(!source.renameTo(target)){
            if(backup.exists())backup.renameTo(target);
            throw new IOException("V54-I02: model yerleştirilemedi");
        }
        deleteTree(backup);
    }
    static void deleteTree(File f) {
        if(!f.exists())return;
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)deleteTree(child);
        f.delete();
    }
}

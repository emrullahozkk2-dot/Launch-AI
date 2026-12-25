package com.emo.launchai;
import java.io.*;
import java.nio.file.*;
public class VoiceModelStoreTest {
    static void require(boolean valid, String msg) {
        if (!valid) throw new AssertionError(msg);
    }
    static void touch(File root, String path) throws IOException {
        File f = new File(root, path);
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), new byte[]{1});
    }
    public static void main(String[] args) throws Exception {
        File work = Files.createTempDirectory("vosk-test").toFile();
        try {
            File archive = new File(args[0]);
            File staging = new File(work, "extract");
            staging.mkdirs();
            VoiceModelStore.extract(archive, staging, () -> {});
            File actual = new File(staging, "vosk-model-small-tr-0.3");
            require(VoiceModelStore.looksComplete(actual), "official Turkish flat model rejected");
            File target = new File(work, "installed");
            VoiceModelStore.install(actual, target);
            require(VoiceModelStore.looksComplete(target), "installed model rejected");
            require(new File(target, "Gr.fst").delete(), "could not simulate broken model");
            require(!VoiceModelStore.looksComplete(target), "missing graph accepted");
            File modern = new File(work, "modern");
            for (String p : new String[]{"am/final.mdl", "conf/model.conf", "conf/mfcc.conf", "graph/HCLG.fst"}) touch(modern, p);
            require(VoiceModelStore.looksComplete(modern), "modern model rejected");
            require(new File(modern, "conf/model.conf").delete(), "could not simulate missing configuration");
            require(!VoiceModelStore.looksComplete(modern), "missing config accepted");
            System.out.println("PASS: actual Turkish ZIP extraction, legacy installation, missing graph, modern model, missing configuration");
        } finally { VoiceModelStore.deleteTree(work); }
    }
}

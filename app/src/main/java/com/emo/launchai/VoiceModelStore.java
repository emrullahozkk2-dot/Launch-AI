package com.emo.launchai;

import java.io.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Validate and replace only the offline speech model, never user preferences. */
final class VoiceModelStore {
    interface Check { void run() throws IOException; }

    private static boolean present(File root, String path) {
        File f = new File(root, path);
        return f.isFile() && f.canRead() && f.length() > 0;
    }

    static boolean looksComplete(File model) {
        // Vosk supports both the original flat v1 layout (Turkish 0.3)
        // and the newer v2 layout. Do not rename or reorganize upstream files.
        boolean legacy = present(model, "final.mdl") && present(model, "mfcc.conf") &&
            (present(model, "HCLG.fst") || (present(model, "HCLr.fst") &&
            present(model, "Gr.fst") && present(model, "disambig_tid.int")));
        boolean modern = present(model, "am/final.mdl") && present(model, "conf/model.conf") &&
            present(model, "conf/mfcc.conf") &&
            (present(model, "graph/HCLG.fst") || (present(model, "graph/HCLr.fst") &&
            present(model, "graph/Gr.fst") && present(model, "graph/disambig_tid.int")));
        return legacy || modern;
    }

    static void extract(File archive, File destination, Check check) throws IOException {
        String base = destination.getCanonicalPath() + File.separator;
        long bytes = 0;
        int entries = 0;
        byte[] buffer = new byte[65536];
        try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                check.run();
                if (++entries > 10000) throw new IOException("Geçersiz model arşivi.");
                File file = new File(destination, entry.getName());
                if (!file.getCanonicalPath().startsWith(base)) throw new IOException("Geçersiz model arşiv yolu.");
                if (entry.isDirectory()) {
                    if (!file.isDirectory() && !file.mkdirs()) throw new IOException("Model klasörü açılamadı.");
                } else {
                    File parent = file.getParentFile();
                    if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Model klasörü açılamadı.");
                    try (FileOutputStream out = new FileOutputStream(file)) {
                        int n;
                        while ((n = in.read(buffer)) != -1) {
                            check.run();
                            bytes += n;
                            if (bytes > 300L * 1024 * 1024) throw new IOException("Model arşivi çok büyük.");
                            out.write(buffer, 0, n);
                        }
                    }
                }
                in.closeEntry();
            }
        }
        if (entries == 0 || bytes == 0) throw new IOException("Model ZIP dosyası okunamadı.");
    }

    static void install(File source, File target) throws IOException {
        if (!looksComplete(source)) throw new IOException("Yeni model geçersiz.");
        File backup = new File(target.getParentFile(), target.getName() + ".old");
        deleteTree(backup);
        if (target.exists() && !target.renameTo(backup)) throw new IOException("Eski model taşınamadı.");
        if (!source.renameTo(target)) {
            if (backup.exists()) backup.renameTo(target);
            throw new IOException("Yeni model yerleştirilemedi.");
        }
        deleteTree(backup);
    }

    static void deleteTree(File f) {
        if (!f.exists()) return;
        File[] children = f.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        f.delete();
    }
}

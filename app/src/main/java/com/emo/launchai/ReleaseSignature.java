package com.emo.launchai;

import com.android.apksig.ApkVerifier;
import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.List;

/** Independent cryptographic check against the established Launch AI release certificate. */
final class ReleaseSignature {
    static final String CERT_SHA256 = "14eb09cd6b2280be5ebc9b1ead8f0a6ed51c3447676335251c987a8791ac51e5";

    static boolean trusted(byte[] certificate) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate);
        StringBuilder hex = new StringBuilder(64);
        for (byte b : digest) {
            hex.append(Character.forDigit((b & 255) >>> 4, 16));
            hex.append(Character.forDigit(b & 15, 16));
        }
        return CERT_SHA256.contentEquals(hex);
    }

    static void verify(File apk) throws Exception {
        ApkVerifier.Result result = new ApkVerifier.Builder(apk)
            .setMinCheckedPlatformVersion(28).build().verify();
        List<X509Certificate> signers = result.getSignerCertificates();
        if (!result.isVerified() || !result.isVerifiedUsingV2Scheme())
            throw new IOException("U55-S01: APK kriptografik imzası geçersiz.");
        if (signers.size() != 1 || !trusted(signers.get(0).getEncoded()))
            throw new IOException("U55-S02: APK resmi Launch AI sertifikasıyla imzalanmamış.");
    }
}

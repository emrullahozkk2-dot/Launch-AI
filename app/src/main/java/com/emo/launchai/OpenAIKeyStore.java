package com.emo.launchai;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

/** Private, device-local encryption for the user's own API key. Never embedded in APK. */
final class OpenAIKeyStore {
    private static final String ALIAS="launchai.openai.key.v1", ENC="openai_key_encrypted", LEGACY="openai_key";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("launchai", Context.MODE_PRIVATE);}
    private static SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key existing=ks.getKey(ALIAS,null);
        if(existing instanceof SecretKey)return (SecretKey)existing;
        if(!create)throw new IllegalStateException("Keystore anahtarı bulunamadı.");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return g.generateKey();
    }
    private static String encrypt(String value)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        return Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
    }
    private static String decrypt(String value)throws Exception{
        String[] parts=value.split(":",2);if(parts.length!=2)throw new IllegalStateException("Şifreli kayıt okunamadı.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    static synchronized void save(Context c,String secret)throws Exception{
        String sealed=encrypt(secret);
        if(!secret.equals(decrypt(sealed)))throw new IllegalStateException("Anahtar doğrulaması başarısız.");
        if(!prefs(c).edit().putString(ENC,sealed).remove(LEGACY).commit())throw new IllegalStateException("Anahtar kaydedilemedi.");
    }
    static synchronized String get(Context c)throws Exception{
        SharedPreferences p=prefs(c);String sealed=p.getString(ENC,"");
        if(!sealed.isEmpty())return decrypt(sealed);
        String old=p.getString(LEGACY,"").trim();
        if(!old.isEmpty()){
            // Retain the old record unless encryption and persistence both succeed.
            try{save(c,old);}catch(Exception unavailable){return old;}
        }
        return old;
    }
    static boolean has(Context c){SharedPreferences p=prefs(c);return !p.getString(ENC,"").isEmpty()||!p.getString(LEGACY,"").isEmpty();}
    static boolean encrypted(Context c){return !prefs(c).getString(ENC,"").isEmpty();}
    static synchronized void remove(Context c){prefs(c).edit().remove(ENC).remove(LEGACY).apply();}
}

package cn.shijing.wallpaper;

import android.security.keystore.*;
import java.security.KeyStore;
import java.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

final class Vault {
    private static final String ALIAS="shijing.v1";
    private static synchronized SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(store.containsAlias(ALIAS)) return (SecretKey)store.getKey(ALIAS,null);
        KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build());
        return gen.generateKey();
    }
    static String seal(String field,String data)throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key());
        c.updateAAD(field.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(c.getIV())+"."+Base64.getEncoder().encodeToString(
            c.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
    static String open(String field,String data)throws Exception {
        int i=data.indexOf('.');
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.getDecoder().decode(data.substring(0,i))));
        c.updateAAD(field.getBytes(StandardCharsets.UTF_8));
        return new String(c.doFinal(Base64.getDecoder().decode(data.substring(i+1))),StandardCharsets.UTF_8);
    }
}

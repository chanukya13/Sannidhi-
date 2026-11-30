package org.sannidhi.nativeapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Caregiver-supplied keys, encrypted with a non-exportable Android Keystore
 * key. Never embedded in the APK, logged, or included in a spoken response. */
final class SecretStore {
    private static final String ALIAS="sannidhi_optional_api_keys_v1";
    private final SharedPreferences prefs;
    SecretStore(Context c){prefs=c.getSharedPreferences("sannidhi_secrets",Context.MODE_PRIVATE);}
    private SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key existing=ks.getKey(ALIAS,null);
        if(existing instanceof SecretKey)return (SecretKey)existing;
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return kg.generateKey();
    }
    synchronized boolean put(String name,String value){
        if(value==null||value.trim().isEmpty())return true;
        try{
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
            byte[] enc=c.doFinal(value.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return prefs.edit().putString(name,Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(enc,Base64.NO_WRAP)).commit();
        }catch(Exception e){return false;}
    }
    synchronized String get(String name){
        try{
            String[] parts=prefs.getString(name,"").split(":");if(parts.length!=2)return "";
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);
        }catch(Exception e){return "";}
    }
    synchronized boolean remove(String name){return prefs.edit().remove(name).commit();}
}

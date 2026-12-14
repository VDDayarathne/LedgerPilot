package com.ledgerpilot.ledgerpilot_backend.reconciliation.application;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
@Component
public class BankCsvCipher {
    private final SecretKeySpec key;private final SecureRandom random=new SecureRandom();
    public BankCsvCipher(@Value("${app.reconciliation.storage-key:${app.documents.storage-key}}")String secret){byte[] value=Base64.getDecoder().decode(secret);if(value.length!=32)throw new IllegalStateException("Bank import encryption requires a 32-byte base64 key.");key=new SecretKeySpec(value,"AES");}
    public byte[] encrypt(byte[] value,String context){byte[] iv=new byte[12];random.nextBytes(iv);byte[] data=crypt(Cipher.ENCRYPT_MODE,value,iv,context);return ByteBuffer.allocate(iv.length+data.length).put(iv).put(data).array();}
    public byte[] decrypt(byte[] value,String context){if(value.length<28)throw new IllegalStateException("Encrypted statement is invalid.");return crypt(Cipher.DECRYPT_MODE,Arrays.copyOfRange(value,12,value.length),Arrays.copyOf(value,12),context);}
    private byte[] crypt(int mode,byte[] data,byte[] iv,String context){try{var c=Cipher.getInstance("AES/GCM/NoPadding");c.init(mode,key,new GCMParameterSpec(128,iv));c.updateAAD(context.getBytes(StandardCharsets.UTF_8));return c.doFinal(data);}catch(GeneralSecurityException e){throw new IllegalStateException("Statement encryption/integrity check failed.",e);}}
}

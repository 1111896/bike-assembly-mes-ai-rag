package com.bikeassembly.service;

import com.bikeassembly.exception.BaseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

@Component
public class FaceTemplateCrypto {
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private final byte[] encryptionKey;
    private final SecureRandom secureRandom = new SecureRandom();
    public FaceTemplateCrypto(@Value("${ai.face.encryption-key:}") String key) { encryptionKey = deriveKey(key); }
    public boolean isConfigured() { return encryptionKey != null; }
    public byte[] encrypt(double[] values) {
        try {
            ByteBuffer plainBuffer = ByteBuffer.allocate(Integer.BYTES + values.length * Double.BYTES);
            plainBuffer.putInt(values.length);
            for (double value : values) plainBuffer.putDouble(value);
            byte[] plain = plainBuffer.array();
            byte[] nonce = new byte[NONCE_BYTES];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(plain);
            return ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
        } catch (Exception e) {
            throw new BaseException("加密人脸模板失败");
        }
    }

    public double[] decrypt(byte[] value) {
        try {
            if (value == null || value.length <= NONCE_BYTES) throw new BaseException("人脸模板无效");
            byte[] nonce = Arrays.copyOf(value, NONCE_BYTES);
            byte[] encrypted = Arrays.copyOfRange(value, NONCE_BYTES, value.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            ByteBuffer buffer = ByteBuffer.wrap(cipher.doFinal(encrypted));
            int size = buffer.getInt();
            if (size != 128) throw new BaseException("人脸模板维度无效");
            double[] result = new double[size];
            for (int i = 0; i < size; i++) {
                result[i] = buffer.getDouble();
                if (!Double.isFinite(result[i])) throw new BaseException("人脸模板包含无效数值");
            }
            return result;
        } catch (BaseException e) {
            throw e;
        } catch (Exception e) {
            throw new BaseException("人脸模板解密失败，已拒绝登录");
        }
    }

    private byte[] deriveKey(String raw) {
        if (raw == null || raw.isBlank()
                || raw.getBytes(StandardCharsets.UTF_8).length < 32) return null;
        try {
            return MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

}

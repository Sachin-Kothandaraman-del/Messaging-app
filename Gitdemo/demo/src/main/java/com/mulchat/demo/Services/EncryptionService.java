package com.mulchat.demo.Services;

import org.springframework.stereotype.Service;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
public class EncryptionService {
    
    // Store encryption keys per chat (in production, use proper key management)
    private final Map<Long, SecretKey> chatKeys = new HashMap<>();
    
    public String generateChatKey(Long chatId) {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(256);
            SecretKey key = keyGenerator.generateKey();
            chatKeys.put(chatId, key);
            return Base64.getEncoder().encodeToString(key.getEncoded());
        } catch (Exception e) {
            throw new RuntimeException("Error generating encryption key", e);
        }
    }
    
    public String encryptMessage(String message, Long chatId) {
        try {
            SecretKey key = getOrCreateKey(chatId);
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] encrypted = cipher.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("Error encrypting message", e);
        }
    }
    
    public String decryptMessage(String encryptedMessage, Long chatId) {
        try {
            SecretKey key = getOrCreateKey(chatId);
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.DECRYPT_MODE, key);
            byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(encryptedMessage));
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Error decrypting message", e);
        }
    }
    
    private SecretKey getOrCreateKey(Long chatId) {
        if (!chatKeys.containsKey(chatId)) {
            generateChatKey(chatId);
        }
        return chatKeys.get(chatId);
    }
    
    public void setChatKey(Long chatId, String base64Key) {
        byte[] decodedKey = Base64.getDecoder().decode(base64Key);
        SecretKey key = new SecretKeySpec(decodedKey, "AES");
        chatKeys.put(chatId, key);
    }
}

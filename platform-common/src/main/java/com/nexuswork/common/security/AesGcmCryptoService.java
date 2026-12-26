package com.nexuswork.common.security;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub PAT·Webhook Secret 등 외부 연동 민감 자격 증명을 AES-256-GCM으로 암호화 저장하고 마스킹한다.
 */
@Slf4j
@Component
public class AesGcmCryptoService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 마스터 키 문자열의 SHA-256 해시로 256비트 AES 키를 초기화한다.
     */
    public AesGcmCryptoService(
            @Value("${nexuswork.crypto.master-key}") String masterKey
    ) {
        this.secretKey = deriveAesKey(masterKey);
        this.secureRandom = new SecureRandom();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 평문 시크릿을 랜덤 12바이트 IV와 함께 AES-256-GCM으로 암호화해 Base64 문자열로 반환한다.
     */
    public String encrypt(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "암호화할 값이 비어 있습니다.");
        }
        byte[] iv = new byte[GCM_IV_LENGTH];
        secureRandom.nextBytes(iv);

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException ex) {
            log.error("Failed to encrypt secret value");
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "자격 증명 암호화에 실패했습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 암호화된 Base64 문자열을 복호화하고 인증 태그를 검증해 원문을 반환한다.
     */
    public String decrypt(String encryptedBase64) {
        if (encryptedBase64 == null || encryptedBase64.isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "복호화할 암호문이 비어 있습니다.");
        }
        try {
            byte[] combined = Base64.getDecoder().decode(encryptedBase64);
            if (combined.length <= GCM_IV_LENGTH) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "유효하지 않은 암호문 형식입니다.");
            }
            ByteBuffer buffer = ByteBuffer.wrap(combined);
            byte[] iv = new byte[GCM_IV_LENGTH];
            buffer.get(iv);
            byte[] cipherBytes = new byte[buffer.remaining()];
            buffer.get(cipherBytes);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            log.error("Failed to decrypt secret value");
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "자격 증명 복호화에 실패했습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 화면·API 응답에 민감 토큰 원문이 노출되지 않도록 끝 4자리만 남기고 마스킹한다.
     */
    public String maskSecret(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            return "****";
        }
        String trimmed = plainText.trim();
        if (trimmed.length() <= 6) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }

    private SecretKey deriveAesKey(String masterKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = digest.digest(masterKey.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}

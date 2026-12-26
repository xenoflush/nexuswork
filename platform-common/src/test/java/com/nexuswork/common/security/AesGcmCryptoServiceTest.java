package com.nexuswork.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: AES-256-GCM 암호화의 랜덤 IV 생성, 복호화 변조 감지 및 시크릿 마스킹을 검증한다.
 */
class AesGcmCryptoServiceTest {

    private final AesGcmCryptoService cryptoService =
            new AesGcmCryptoService("unit-test-master-key-for-aes-256-gcm");

    @Test
    void encryptAndDecrypt_usesRandomIvAndRestoresPlaintext() {
        String plain = "ghp_superSecretToken9876";

        String encrypted1 = cryptoService.encrypt(plain);
        String encrypted2 = cryptoService.encrypt(plain);

        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(cryptoService.decrypt(encrypted1)).isEqualTo(plain);
        assertThat(cryptoService.decrypt(encrypted2)).isEqualTo(plain);
    }

    @Test
    void decrypt_rejectsTamperedCiphertext() {
        String encrypted = cryptoService.encrypt("webhook-secret-123456");
        char lastChar = encrypted.charAt(encrypted.length() - 1);
        char flipped = (lastChar == 'A') ? 'B' : 'A';
        String tampered = encrypted.substring(0, encrypted.length() - 1) + flipped;

        assertThatThrownBy(() -> cryptoService.decrypt(tampered))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void maskSecret_hidesSensitivePrefixAndShortValues() {
        assertThat(cryptoService.maskSecret("ghp_1234567890abcd")).isEqualTo("****abcd");
        assertThat(cryptoService.maskSecret("short")).isEqualTo("****");
        assertThat(cryptoService.maskSecret("")).isEqualTo("****");
    }
}

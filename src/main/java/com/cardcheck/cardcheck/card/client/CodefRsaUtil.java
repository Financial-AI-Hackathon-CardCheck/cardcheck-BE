package com.cardcheck.cardcheck.card.client;

import com.cardcheck.cardcheck.card.exception.CodefApiException;

import javax.crypto.Cipher;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * CODEF에 계정 비밀번호를 전달하기 전, CODEF가 발급한 public_key로 RSA 암호화한다.
 * codef-java(공식 SDK) 저장소의 RSAUtil과 동일한 방식(X.509 SubjectPublicKeyInfo + RSA/ECB/PKCS1Padding)을 사용한다.
 */
public final class CodefRsaUtil {

    private static final String KEY_ALGORITHM = "RSA";
    private static final String CIPHER_TRANSFORMATION = "RSA/ECB/PKCS1Padding";

    private CodefRsaUtil() {
    }

    public static String encrypt(String plainText, String base64PublicKey) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(base64PublicKey);
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance(KEY_ALGORITHM);
            PublicKey publicKey = keyFactory.generatePublic(keySpec);

            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, publicKey);
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new CodefApiException("비밀번호 암호화에 실패했습니다.");
        }
    }
}

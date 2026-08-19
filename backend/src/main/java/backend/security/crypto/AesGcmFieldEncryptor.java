package backend.security.crypto;

import backend.config.OrderDataEncryptionProperties;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * AES-GCM field encryptor for order and payment string columns.
 * <p>
 * Stored form is {@code v1:} plus Base64({@code IV || ciphertext || tag}). Values without
 * the prefix are treated as legacy plaintext (dual-read). A malformed {@code v1:} blob
 * fails closed. The key is never written to logs or exception messages.
 * </p>
 *
 * @see <a href="https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html">OWASP Cryptographic Storage</a>
 */
public class AesGcmFieldEncryptor implements FieldEncryptor {

    static final String VERSION_PREFIX = "v1:";

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int AUTH_TAG_BITS = 128;
    private static final int KEY_LENGTH_BYTES = 32;
    private static final String KEY_REQUIREMENT =
            "app.order-data.encryption-key must be a Base64-encoded 256-bit AES key";

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesGcmFieldEncryptor(OrderDataEncryptionProperties properties) {
        this.secretKey = decodeKey(properties.getEncryptionKey());
    }

    @Override
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        try {
            return VERSION_PREFIX + encryptGcm(plaintext);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to encrypt order data", exception);
        }
    }

    @Override
    public String decrypt(String stored) {
        if (stored == null) {
            return null;
        }
        if (!stored.startsWith(VERSION_PREFIX)) {
            return stored;
        }
        try {
            return decryptGcm(stored.substring(VERSION_PREFIX.length()));
        } catch (IllegalArgumentException | GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to decrypt order data", exception);
        }
    }

    private String encryptGcm(String plaintext) throws GeneralSecurityException {
        byte[] iv = new byte[IV_LENGTH];
        secureRandom.nextBytes(iv);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(AUTH_TAG_BITS, iv));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(concat(iv, ciphertext));
    }

    private String decryptGcm(String payload) throws GeneralSecurityException {
        byte[] combined = Base64.getDecoder().decode(payload);
        if (combined.length <= IV_LENGTH) {
            throw new GeneralSecurityException("Ciphertext is too short");
        }
        byte[] iv = Arrays.copyOfRange(combined, 0, IV_LENGTH);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(AUTH_TAG_BITS, iv));
        byte[] plaintext = cipher.doFinal(combined, IV_LENGTH, combined.length - IV_LENGTH);
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    private static byte[] concat(byte[] iv, byte[] ciphertext) {
        byte[] combined = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);
        return combined;
    }

    private static SecretKey decodeKey(String encodedKey) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(KEY_REQUIREMENT);
        }
        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new IllegalStateException(KEY_REQUIREMENT);
        }
        return new SecretKeySpec(keyBytes, "AES");
    }
}

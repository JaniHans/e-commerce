package backend.security.crypto;

import org.springframework.stereotype.Component;

/**
 * Static access to {@link FieldEncryptor} for JPA {@code UserType} and converters.
 * <p>
 * Those types need a no-arg constructor; Spring injects the active encryptor
 * here at startup. Tests can call {@link #setEncryptor(FieldEncryptor)} directly.
 * </p>
 */
@Component
public class CryptoSupport {

    private static FieldEncryptor encryptor = new NoOpFieldEncryptor();

    public CryptoSupport(FieldEncryptor encryptor) {
        CryptoSupport.encryptor = encryptor;
    }

    /**
     * Replaces the encryptor used by JPA mappings (tests and application wiring).
     *
     * @param encryptor implementation to use; {@code null} falls back to no-op
     */
    public static void setEncryptor(FieldEncryptor encryptor) {
        CryptoSupport.encryptor = encryptor != null ? encryptor : new NoOpFieldEncryptor();
    }

    /**
     * Encrypts a value for a database column.
     *
     * @param plaintext entity attribute, or {@code null}
     * @return value to persist
     */
    public static String encrypt(String plaintext) {
        return encryptor.encrypt(plaintext);
    }

    /**
     * Decrypts a value loaded from a database column.
     *
     * @param stored column value, or {@code null}
     * @return entity attribute
     */
    public static String decrypt(String stored) {
        return encryptor.decrypt(stored);
    }
}

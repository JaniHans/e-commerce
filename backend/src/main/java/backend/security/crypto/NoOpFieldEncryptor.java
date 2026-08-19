package backend.security.crypto;

/**
 * Identity encryptor retained for unit tests and {@link CryptoSupport} fallback.
 * <p>
 * Not a Spring bean. Production uses {@link AesGcmFieldEncryptor}.
 * </p>
 */
public class NoOpFieldEncryptor implements FieldEncryptor {

    @Override
    public String encrypt(String plaintext) {
        return plaintext;
    }

    @Override
    public String decrypt(String stored) {
        return stored;
    }
}

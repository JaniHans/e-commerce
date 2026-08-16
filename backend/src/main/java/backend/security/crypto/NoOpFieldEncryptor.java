package backend.security.crypto;

import org.springframework.stereotype.Component;

/**
 * Identity encryptor used until SC-11.0 enables AES-GCM at rest.
 * <p>
 * Round-trip leaves the value unchanged so checkout can persist PII now and
 * swap the bean later without migrating entity code.
 * </p>
 */
@Component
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

package backend.security.crypto;

/**
 * Encrypts and decrypts string fields stored in the database.
 * <p>
 * SC-8.0 uses an identity implementation. SC-11.0 replaces it with AES-GCM
 * without changing entity mappings or checkout DTOs.
 * </p>
 *
 * @see <a href="https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html">OWASP Cryptographic Storage</a>
 */
public interface FieldEncryptor {

    /**
     * Protects a plaintext value for persistence.
     *
     * @param plaintext value to store, or {@code null}
     * @return ciphertext (or the same value for the no-op implementation)
     */
    String encrypt(String plaintext);

    /**
     * Restores a persisted value to plaintext.
     *
     * @param stored value loaded from the database, or {@code null}
     * @return plaintext (or the same value for the no-op implementation)
     */
    String decrypt(String stored);
}

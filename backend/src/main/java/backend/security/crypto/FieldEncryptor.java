package backend.security.crypto;

/**
 * Encrypts and decrypts string fields stored in the database.
 * <p>
 * Production uses AES-GCM ({@code AesGcmFieldEncryptor}). Checkout DTOs stay plaintext;
 * only JPA mappings persist ciphertext.
 * </p>
 *
 * @see <a href="https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html">OWASP Cryptographic Storage</a>
 */
public interface FieldEncryptor {

    /**
     * Protects a plaintext value for persistence.
     *
     * @param plaintext value to store, or {@code null}
     * @return versioned ciphertext, or {@code null}
     */
    String encrypt(String plaintext);

    /**
     * Restores a persisted value to plaintext.
     *
     * @param stored value loaded from the database, or {@code null}
     * @return plaintext, or {@code null}
     */
    String decrypt(String stored);
}

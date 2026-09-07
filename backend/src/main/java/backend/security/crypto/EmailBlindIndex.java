package backend.security.crypto;

import backend.config.OrderDataEncryptionProperties;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Locale;

/**
 * Produces a deterministic, keyed lookup value for normalized email addresses.
 * The lookup key is domain-separated from the AES key before use.
 */
public final class EmailBlindIndex {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final byte[] KEY_CONTEXT =
            "app-user-email-blind-index-v1".getBytes(StandardCharsets.UTF_8);
    private static final int KEY_LENGTH_BYTES = 32;
    private static final String KEY_REQUIREMENT =
            "app.order-data.encryption-key must be a Base64-encoded 256-bit key";

    private final byte[] lookupKey;

    public EmailBlindIndex(OrderDataEncryptionProperties properties) {
        byte[] encryptionKey = decodeKey(properties.getEncryptionKey());
        this.lookupKey = hmac(encryptionKey, KEY_CONTEXT);
    }

    /**
     * Normalizes and hashes an email for equality lookup without exposing the address.
     *
     * @param email plaintext email
     * @return URL-safe HMAC value, or {@code null} for {@code null}
     */
    public String hash(String email) {
        if (email == null) {
            return null;
        }
        byte[] digest = hmac(lookupKey, normalize(email).getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    public boolean matches(String email, String expectedHash) {
        if (email == null || expectedHash == null) {
            return email == null && expectedHash == null;
        }
        return MessageDigest.isEqual(
                hash(email).getBytes(StandardCharsets.US_ASCII),
                expectedHash.getBytes(StandardCharsets.US_ASCII));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static byte[] hmac(byte[] key, byte[] value) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            return mac.doFinal(value);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to calculate email lookup value", exception);
        }
    }

    private static byte[] decodeKey(String encodedKey) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(KEY_REQUIREMENT);
        }
        if (key.length != KEY_LENGTH_BYTES) {
            throw new IllegalStateException(KEY_REQUIREMENT);
        }
        return key;
    }
}

package backend.security.twofactor;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates and hashes single-use recovery codes.
 * <p>
 * Codes are high-entropy Base32 strings shown to the user once. Only the SHA-256 hash
 * of the normalised code is stored, mirroring the hashing approach used for refresh and
 * password-reset tokens.
 * </p>
 */
@Component
public class RecoveryCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int GROUP_LENGTH = 5;
    private static final int GROUPS_PER_CODE = 2;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a batch of formatted recovery codes (e.g. {@code 4F2K9-7QX3M}).
     *
     * @param count the number of codes to generate
     * @return the freshly generated plaintext codes
     */
    public List<String> generate(int count) {
        List<String> codes = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            codes.add(generateSingle());
        }
        return codes;
    }

    /**
     * Hashes a recovery code for storage or lookup.
     * <p>
     * Normalises the code by removing formatting and upper-casing before hashing so that
     * user-entered codes match regardless of separators or case.
     * </p>
     *
     * @param rawCode the plaintext code
     * @return the Base64URL-encoded SHA-256 hash of the normalised code
     */
    public String hash(String rawCode) {
        String normalized = normalize(rawCode);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(normalized.getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private String generateSingle() {
        StringBuilder builder = new StringBuilder();
        for (int group = 0; group < GROUPS_PER_CODE; group++) {
            if (group > 0) {
                builder.append('-');
            }
            for (int position = 0; position < GROUP_LENGTH; position++) {
                builder.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
            }
        }
        return builder.toString();
    }

    private String normalize(String rawCode) {
        return rawCode.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }
}

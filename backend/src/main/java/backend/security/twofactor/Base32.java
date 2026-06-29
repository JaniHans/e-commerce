package backend.security.twofactor;

import java.io.ByteArrayOutputStream;
import java.util.Locale;

/**
 * Minimal RFC 4648 Base32 codec (no padding) used to exchange TOTP shared secrets
 * with authenticator applications.
 * <p>
 * Authenticator apps expect the shared secret encoded with the standard Base32
 * alphabet; this avoids pulling in an external dependency for a small, well-defined
 * transformation.
 * </p>
 */
public final class Base32 {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Base32() {
        /* utility class */
    }

    /**
     * Encodes raw bytes into an unpadded Base32 string.
     *
     * @param data the bytes to encode
     * @return the Base32 representation
     */
    public static String encode(byte[] data) {
        StringBuilder builder = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;
        for (byte value : data) {
            buffer = (buffer << 8) | (value & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                bitsLeft -= 5;
                builder.append(ALPHABET.charAt((buffer >> bitsLeft) & 0x1F));
            }
        }
        if (bitsLeft > 0) {
            builder.append(ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        }
        return builder.toString();
    }

    /**
     * Decodes an unpadded, case-insensitive Base32 string back into raw bytes.
     *
     * @param encoded the Base32 string (padding and whitespace are ignored)
     * @return the decoded bytes
     * @throws IllegalArgumentException if the input contains a non-Base32 character
     */
    public static byte[] decode(String encoded) {
        String normalized = encoded.trim().replace("=", "").toUpperCase(Locale.ROOT);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsLeft = 0;
        for (int index = 0; index < normalized.length(); index++) {
            int value = ALPHABET.indexOf(normalized.charAt(index));
            if (value < 0) {
                throw new IllegalArgumentException("Invalid Base32 character");
            }
            buffer = (buffer << 5) | value;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                bitsLeft -= 8;
                output.write((buffer >> bitsLeft) & 0xFF);
            }
        }
        return output.toByteArray();
    }
}

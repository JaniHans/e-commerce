package backend.security;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;


public class RefreshTokenGenerator {
    private RefreshTokenGenerator() {
        /* This utility class should not be instantiated */
    }


    private static final SecureRandom secureRandom = new SecureRandom();

    public static byte[] refreshToken() {

        // one byte is 8 bits
        // [ byte0 ][ byte1 ][ byte2 ][ byte3 ] ... [ byte31 ]
        // byte0 = 01101010
        byte bytes[] = new byte[32]; // 256 bits memory OWASP session token entry guidance
        secureRandom.nextBytes(bytes);

        // Base64 encoding for transportation
        String token = Base64.getUrlEncoder().encodeToString(bytes);

        return bytes;
    }
    public static String hashToken(byte array[]) {
        // Hashing
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return Base64.getUrlEncoder().encodeToString(md.digest(array));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
    public static String transportToken(byte array[]) {
        return Base64.getUrlEncoder().encodeToString(array);
    }
    public static byte[] transportedTokenToBytes(String token) {
        return Base64.getUrlDecoder().decode(token);
    }
}

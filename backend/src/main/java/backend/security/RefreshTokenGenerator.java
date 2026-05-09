package backend.security;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;


public class RefreshTokenGenerator {

    private static final SecureRandom secureRandom = new SecureRandom();

    public static String refreshToken() throws NoSuchAlgorithmException {

        // one byte is 8 bits
        // [ byte0 ][ byte1 ][ byte2 ][ byte3 ] ... [ byte31 ]
        // byte0 = 01101010
        byte bytes[] = new byte[32]; // 256 bits memory OWASP session token entroy guidance
        secureRandom.nextBytes(bytes);

        // Base64 encoding for transportation
        String token = Base64.getUrlEncoder().encodeToString(bytes);

        // Hashing
        // return the algorithm
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        return Base64.getUrlEncoder().encodeToString(digest.digest(bytes));
    }
}

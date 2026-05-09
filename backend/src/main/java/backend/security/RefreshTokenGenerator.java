package backend.security;

import java.security.SecureRandom;
import java.util.Base64;

public class RefreshTokenGenerator {

    private static final SecureRandom secureRandom = new SecureRandom();

    public String refreshToken() {

        // one byte is 8 bits
        // [ byte0 ][ byte1 ][ byte2 ][ byte3 ] ... [ byte31 ]
        // byte0 = 01101010
        byte bytes[] = new byte[32]; // 256 bits memory OWASP session token entroy guidance
        secureRandom.nextBytes(bytes);

        // Base64 encoding for transportation
        String token = Base64.getEncoder().encodeToString(bytes);

        // Hashing

    }
}

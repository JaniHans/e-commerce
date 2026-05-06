package backend.service.auth;

import backend.config.JwtProperties;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;


import java.time.Instant;
import java.util.UUID;


@Service
public class JwtTokenService {


    public JwtTokenService(JwtProperties jwtProperties, JwtEncoder jwtEncoder, JwtDecoder jwtDecoder) {
        this.jwtProperties = jwtProperties;
        this.jwtEncoder = jwtEncoder;
        this.jwtDecoder = jwtDecoder;
    }

    public final JwtProperties jwtProperties;
    public final JwtEncoder jwtEncoder;
    public final JwtDecoder jwtDecoder;

    /**
     * Generates a JWT access token for the authenticated user.
     * @param authentication the authentication object containing the user's credentials and details
     * @return a string representing the encoded JWT access token
     */
    public String generateAccessToken(Authentication authentication) {

        Instant now = Instant.now();

        String subject = authentication.getName(); // subject
        Instant iat = now; // iat
        Instant exp = now.plus(jwtProperties.getAccessExpiry()); // exp
        String jti = UUID.randomUUID().toString(); // unique ID

       return jwtEncoder.encode(JwtEncoderParameters.from(
               JwtClaimsSet.builder()
                       .subject(subject)
                       .issuedAt(iat)
                       .expiresAt(exp)
                       .id(jti)
                       .build())).getTokenValue();

    }

    public long extractUserId(String token) {

    }

    public boolean isTokenValid(String token) {

    }

}

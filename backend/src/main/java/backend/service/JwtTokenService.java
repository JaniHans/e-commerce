package backend.service;

import backend.config.JwtProperties;
import backend.entity.User;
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
    //! JwtEncoder contract type requested by your service
    public final JwtEncoder jwtEncoder;
    public final JwtDecoder jwtDecoder;

    /**
     * Builds the payload on claims
     * @param authentication the authentication object containing the user's credentials and details
     * @return a string representing the encoded JWT access token
     */
    public String generateAccessTokenOnLogin(Authentication authentication) {

        Instant now = Instant.now();

        String subject = authentication.getName(); // subject
        Instant iat = now; // iat
        Instant exp = now.plus(jwtProperties.getAccessExpiry()); // exp
        String jti = UUID.randomUUID().toString(); // unique ID

        // jwtEncoder is the injected NimbusJwtEncoder implementation
        // header - produced by the encoder unless you pass an explicitly JWsHeader
        //  .payload - produced from JwtClaimsSet
        //   .signature - produced by NimbusJwtEncoder using the configured secret key

       return jwtEncoder.encode(JwtEncoderParameters.from(
               JwtClaimsSet.builder()
                       .subject(subject)
                       .issuedAt(iat)
                       .expiresAt(exp)
                       .id(jti)
                       .build())).getTokenValue();

    }

    /**
     * Generates a JWT access token for the authenticated user.
     * @param user the authentication object containing the user's credentials and details
     * @return a string representing the encoded JWT access token
     */
    public String generateAccessTokenOnRefresh(User user) {

        Instant now = Instant.now();

        String subject = user.getEmail(); // subject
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


}

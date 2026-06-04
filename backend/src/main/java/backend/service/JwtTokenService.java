package backend.service;

import backend.config.JwtProperties;
import backend.entity.User;
import backend.security.SecurityUser;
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

    public JwtTokenService(JwtProperties jwtProperties, JwtEncoder jwtEncoder) {
        this.jwtProperties = jwtProperties;
        this.jwtEncoder = jwtEncoder;

    }

    public final JwtProperties jwtProperties;
    //! JwtEncoder contract type requested by your service
    public final JwtEncoder jwtEncoder;

    /**
     * Builds the payload on claims
     * @param authentication the authentication object containing the user's credentials and details
     * @return a string representing the encoded JWT access token
     */
    public String generateAccessTokenOnLogin(Authentication authentication) {

        Instant now = Instant.now();

        SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
        String sub = securityUser.getId().toString();
        String role = securityUser.getRole().toString();
        Instant iat = now; // iat
        Instant exp = now.plus(jwtProperties.getAccessExpiry()); // exp
        String jti = UUID.randomUUID().toString(); // unique ID

        // jwtEncoder is the injected NimbusJwtEncoder implementation
        // header - produced by the encoder unless you pass an explicitly JWsHeader
        //  .payload - produced from JwtClaimsSet
        //   .signature - produced by NimbusJwtEncoder using the configured secret key

       return jwtEncoder.encode(JwtEncoderParameters.from(
               JwtClaimsSet.builder()
                       .subject(sub)
                       .issuedAt(iat)
                       .expiresAt(exp)
                       .id(jti)
                       .claim("Role", role)
                       .build())).getTokenValue();

    }

    /**
     * Generates a JWT access token for the authenticated user.
     * @param user the authentication object containing the user's credentials and details
     * @return a string representing the encoded JWT access token
     */
    public String generateAccessTokenOnRefresh(User user) {

        Instant now = Instant.now();

        String subject = user.getId().toString(); // subject
        String role = user.getAuthority().getRole().toString();
        Instant iat = now; // iat
        Instant exp = now.plus(jwtProperties.getAccessExpiry()); // exp
        String jti = UUID.randomUUID().toString(); // unique ID

        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwtClaimsSet.builder()
                        .subject(subject)
                        .issuedAt(iat)
                        .expiresAt(exp)
                        .claim("Role", role)
                        .id(jti)
                        .build())).getTokenValue();

    }
}

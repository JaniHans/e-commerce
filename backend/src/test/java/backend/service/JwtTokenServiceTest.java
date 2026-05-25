package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import backend.config.JwtProperties;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtTokenServiceTest {

    private JwtTokenService jwtTokenService;
    private NimbusJwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));

        byte[] secretBytes = "01234567890123456789012345678901".getBytes();
        jwtProperties.setAccessSecret(Base64.getEncoder().encodeToString(secretBytes));
        SecretKey secretKey = new SecretKeySpec(secretBytes, "HmacSHA256");

        jwtDecoder = NimbusJwtDecoder.withSecretKey(secretKey).build();
        jwtTokenService = new JwtTokenService(
                jwtProperties,
                NimbusJwtEncoder.withSecretKey(secretKey).build(),
                jwtDecoder
        );
    }

    @Test
    void accessTokenContainsSubjectIssuedAtExpirationAndId() {
        Authentication authentication = Mockito.mock(Authentication.class);
        when(authentication.getName()).thenReturn("shopper@example.test");

        String tokenValue = jwtTokenService.generateAccessTokenOnLogin(authentication);
        Jwt token = jwtDecoder.decode(tokenValue);

        assertThat(token.getSubject()).isEqualTo("shopper@example.test");
        assertThat(token.getIssuedAt()).isNotNull();
        assertThat(token.getExpiresAt()).isNotNull();
        assertThat(token.getExpiresAt()).isAfter(token.getIssuedAt());
        assertThat(token.getId()).isNotBlank();
    }
}

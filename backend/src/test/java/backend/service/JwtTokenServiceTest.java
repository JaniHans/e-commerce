package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import backend.config.JwtProperties;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.security.SecurityUser;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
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
                NimbusJwtEncoder.withSecretKey(secretKey).build()

        );
    }

    @Test
    void loginAccessTokenContainsUserIdRoleIssuedAtExpirationAndId() {
        User user = userWithAuthority(Role.USER);
        Authentication authentication = Mockito.mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new SecurityUser(user, "bcrypt-hash"));

        String tokenValue = jwtTokenService.generateAccessTokenOnLogin(authentication);
        Jwt token = jwtDecoder.decode(tokenValue);

        assertThat(token.getSubject()).isEqualTo(user.getId().toString());
        assertThat(token.getClaimAsString("Role")).isEqualTo("USER");
        assertThat(token.getIssuedAt()).isNotNull();
        assertThat(token.getExpiresAt()).isNotNull();
        assertThat(token.getExpiresAt()).isAfter(token.getIssuedAt());
        assertThat(token.getId()).isNotBlank();
    }

    @Test
    void refreshAccessTokenContainsUserIdRoleIssuedAtExpirationAndId() {
        User user = userWithAuthority(Role.ADMIN);

        String tokenValue = jwtTokenService.generateAccessTokenOnRefresh(user);
        Jwt token = jwtDecoder.decode(tokenValue);

        assertThat(token.getSubject()).isEqualTo(user.getId().toString());
        assertThat(token.getClaimAsString("Role")).isEqualTo("ADMIN");
        assertThat(token.getIssuedAt()).isNotNull();
        assertThat(token.getExpiresAt()).isAfter(token.getIssuedAt());
        assertThat(token.getId()).isNotBlank();
    }

    private static User userWithAuthority(Role role) {
        Authority authority = new Authority();
        authority.setRole(role);

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("shopper@example.test");
        user.setAuthority(authority);
        return user;
    }
}

package backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {
    private final JwtProperties jwtProperties;

    public JwtConfig(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    @Bean
    public JwtEncoder jwtSigning()  {

        byte[] array = Base64.getDecoder().decode(jwtProperties.getAccessSecret());

        SecretKey secret = new SecretKeySpec(array, "HmacSHA256");

        // implementation object at runtime
        return NimbusJwtEncoder.withSecretKey(secret).build();
    }

    /**
     * Injectable bean for JWT infrastructure, which is used by SecurityFilterChain JWT config at customizer with defaults
     * @return a configured instance of {@link JwtDecoder} for JWT validation
     */
    @Bean
    public JwtDecoder jwtValidation() {
        byte[] array = Base64.getDecoder().decode(jwtProperties.getAccessSecret());

        SecretKey secret = new SecretKeySpec(array, "HmacSHA256");

        return NimbusJwtDecoder.withSecretKey(secret).build();
    }
}

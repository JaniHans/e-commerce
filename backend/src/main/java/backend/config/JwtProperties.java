package backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;


import javax.crypto.SecretKey;
import java.time.Duration;


@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private Duration accessExpiry;
    private Duration refreshExpiry;
    private String accessSecret;
    private String refreshSecret;

    public Duration getAccessExpiry() {
        return accessExpiry;
    }

    public void setAccessExpiry(Duration accessExpiry) {
        this.accessExpiry = accessExpiry;
    }

    public Duration getRefreshExpiry() {
        return refreshExpiry;
    }

    public void setRefreshExpiry(Duration refreshExpiry) {
        this.refreshExpiry = refreshExpiry;
    }

    public String getAccessSecret() {
        return accessSecret;
    }

    public void setAccessSecret(String accessSecret) {
        this.accessSecret = accessSecret;
    }

    public String getRefreshSecret() {
        return refreshSecret;
    }

    public void setRefreshSecret(String refreshSecret) {
        this.refreshSecret = refreshSecret;
    }
}

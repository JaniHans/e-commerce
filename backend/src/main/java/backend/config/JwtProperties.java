package backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;


@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    // config binds duration with string d means day min means minutes etc and converts it into seconds
    private Duration accessExpiry;
    private Duration refreshExpiry;
    private String accessSecret;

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

}

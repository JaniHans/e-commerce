package backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.oauth")
public class OAuthLoginProperties {

    // Browser destination after the backend has completed Google login and set the app refresh cookie.
    private String successRedirectUrl = "http://localhost:5173/oauth/callback";

    // Generic frontend failure destination. Do not leak provider/protocol error details through the URL.
    private String failureRedirectUrl = "http://localhost:5173/login?oauth=failed";

    // Frontend second-factor page used when the resolved user has app-level 2FA enabled.
    // Receives the single-use challenge id as a query parameter; never an app token.
    private String twoFactorRedirectUrl = "http://localhost:5173/2fa/verify";
}

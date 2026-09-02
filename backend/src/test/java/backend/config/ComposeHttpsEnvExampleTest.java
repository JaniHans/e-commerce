package backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ComposeHttpsEnvExampleTest {

    @Test
    void composeExampleUsesHttpsOriginAndSecureCookies() throws Exception {
        Path envExample = Path.of("..", ".env.example");
        assertThat(envExample).exists();
        String text = Files.readString(envExample);
        assertThat(text).contains("VITE_API_URL=https://localhost/api");
        assertThat(text).contains("APP_CORS_ALLOWED_ORIGINS=https://localhost");
        assertThat(text).contains("OAUTH_SUCCESS_REDIRECT_URL=https://localhost/oauth/callback");
        assertThat(text).contains("CART_GUEST_COOKIE_SECURE=true");
        assertThat(text).contains("CHECKOUT_GUEST_ORDER_COOKIE_SECURE=true");
        assertThat(text).contains("AUTH_REFRESH_COOKIE_SECURE=true");
    }
}

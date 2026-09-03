package backend.service;

import backend.config.AuthCookieProperties;

public final class AuthCookieTestSupport {

    private AuthCookieTestSupport() {
    }

    public static AuthCookieService insecure() {
        return withSecure(false);
    }

    public static AuthCookieService withSecure(boolean secure) {
        AuthCookieProperties properties = new AuthCookieProperties();
        properties.setRefreshCookieSecure(secure);
        return new AuthCookieService(properties);
    }
}

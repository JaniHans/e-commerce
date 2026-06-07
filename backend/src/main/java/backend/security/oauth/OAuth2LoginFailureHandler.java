package backend.security.oauth;

import backend.config.OAuthLoginProperties;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final OAuthLoginProperties oAuthLoginProperties;

    public OAuth2LoginFailureHandler(OAuthLoginProperties oAuthLoginProperties) {
        this.oAuthLoginProperties = oAuthLoginProperties;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        // Clear any partial authentication state before returning the browser to the frontend.
        SecurityContextHolder.clearContext();
        response.sendRedirect(oAuthLoginProperties.getFailureRedirectUrl());
    }
}

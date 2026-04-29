package backend.service.auth;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;

    public AuthService(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    public LoginResponse login(LoginRequest loginRequest) {
        Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(
                loginRequest.getUserNameOrEmail(),
                loginRequest.getPassword()
        );
        Authentication result = authenticationManager.authenticate(request);
    }
}

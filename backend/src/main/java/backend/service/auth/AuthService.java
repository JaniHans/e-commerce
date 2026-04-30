package backend.service.auth;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;

    public AuthService(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    public String login(LoginRequest loginRequest) {

        Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(
                loginRequest.getUserNameOrEmail(),
                loginRequest.getPassword()
        );
        Authentication result = authenticationManager.authenticate(request);

        if (result.isAuthenticated()) {
            return "Token";
        }
    }
    public SignUpResponse register(SignUpRequest signUpRequest) {

    }
}

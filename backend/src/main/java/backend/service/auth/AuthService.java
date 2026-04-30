package backend.service.auth;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.User;
import backend.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AuthService {


    public AuthService(AuthenticationManager authenticationManager, JpaUserDetailsService jpaUserDetailsService, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.jpaUserDetailsService = jpaUserDetailsService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private final AuthenticationManager authenticationManager;
    private final JpaUserDetailsService jpaUserDetailsService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;



    public LoginResponse login(LoginRequest loginRequest) {

        UserDetails securedUser = jpaUserDetailsService.loadUserByUsername(loginRequest.getUserNameOrEmail());

        Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(
               securedUser.getUsername(),
                securedUser.getPassword()
        );
        Authentication result = authenticationManager.authenticate(request);

        if (!result.isAuthenticated()) {
            return new LoginResponse(false, "you are not logged in");
        }
        return new LoginResponse(true, "You are logged in");
    }
    public SignUpResponse register(SignUpRequest signUpRequest) {

        if (userRepository.existsUserByUsername(signUpRequest.getUserNameOrEmail())) {
            throw new RuntimeException("Username already exists" + signUpRequest.getUserNameOrEmail());
        }
        if (userRepository.existsUserByEmail(signUpRequest.getUserNameOrEmail())) {
            throw new RuntimeException("Email already exists" + signUpRequest.getUserNameOrEmail());
        }
        User user = new User();
        if (JpaUserDetailsService.isEmail(signUpRequest.getUserNameOrEmail())) {
            user.setEmail(signUpRequest.getUserNameOrEmail());
        } else {
            user.setUsername(signUpRequest.getUserNameOrEmail());
        }
        user.setHashedPassword(passwordEncoder.encode(signUpRequest.getPassword()));
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        return new SignUpResponse(true, "Account registered");
    }
}

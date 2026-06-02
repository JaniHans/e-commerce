package backend.service;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.User;
import backend.exception.DuplicateException;
import backend.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
public class AuthService {


    private final AuthenticationManager authenticationManager;
    private final JpaUserDetailsService jpaUserDetailsService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;


    public AuthService(AuthenticationManager authenticationManager, JpaUserDetailsService jpaUserDetailsService, UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService, JwtProperties jwtProperties) {
        this.authenticationManager = authenticationManager;
        this.jpaUserDetailsService = jpaUserDetailsService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
    }

    private final JwtProperties jwtProperties;

    public LoginResponse login(LoginRequest loginRequest) {

        Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(
                    loginRequest.getUserNameOrEmail(),
                    loginRequest.getPassword()
            );
        Authentication result = authenticationManager.authenticate(request);

        Optional<User> user = userRepository.findUserByEmail(result.getName());


        String token = jwtTokenService.generateAccessTokenOnLogin(result);

        return new LoginResponse(user.get().getId().toString(), token, "Bearer", jwtProperties.getAccessExpiry().getSeconds(), "You are logged in", true);

    }
    public SignUpResponse register(SignUpRequest signUpRequest) {

        if (userRepository.existsUserByEmail(signUpRequest.getEmail())) {
            throw new DuplicateException("Email already exists");
        }
        User user = new User();
        user.setEmail(signUpRequest.getEmail());
        user.setHashedPassword(passwordEncoder.encode(signUpRequest.getPassword()));
        user.setCreatedAt(Instant.now());
        userRepository.save(user);


        return new SignUpResponse(user.getId().toString(), signUpRequest.getEmail(),user.getCreatedAt(),true, "Account registered", true);
    }
}

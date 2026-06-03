package backend.service;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.DuplicateException;
import backend.repository.AuthorityRepository;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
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
    private final UserRepository userRepository;
    private final AuthorityRepository authorityRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager, UserRepository userRepository, AuthorityRepository authorityRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService, JwtProperties jwtProperties) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.authorityRepository = authorityRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
    }

    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;



    public LoginResponse login(LoginRequest loginRequest) {

        Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(
                    loginRequest.getUserNameOrEmail(),
                    loginRequest.getPassword()
            );
        Authentication result = authenticationManager.authenticate(request);

        SecurityUser securityUser = (SecurityUser) result.getPrincipal();

        String token = jwtTokenService.generateAccessTokenOnLogin(result);


        return new LoginResponse(securityUser.getId().toString(), token, "Bearer", jwtProperties.getAccessExpiry().getSeconds(), "You are logged in", true, securityUser.getRole().toString());

    }
    public SignUpResponse register(SignUpRequest signUpRequest) {

        if (userRepository.existsUserByEmail(signUpRequest.getEmail())) {
            throw new DuplicateException("Email already exists");
        }

        //Authority
        Authority authority = new Authority();
        authority.setGoogleAuthorized(false);
        authority.setRole(Role.USER);
        authorityRepository.save(authority);

        //User
        User user = new User();
        user.setEmail(signUpRequest.getEmail());
        user.setHashedPassword(passwordEncoder.encode(signUpRequest.getPassword()));
        user.setCreatedAt(Instant.now());
        user.setAuthority(authority);
        userRepository.save(user);

        return new SignUpResponse(user.getId().toString(), signUpRequest.getEmail(),user.getCreatedAt(),true, "Account registered", "guest");
    }
}

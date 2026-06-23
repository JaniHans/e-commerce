package backend.service;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.Authority;
import backend.entity.PasswordCredential;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.DuplicateException;
import backend.repository.AuthorityRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.UserRepository;
import backend.security.SecurityUser;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;


@Service
public class AuthService {


    private final AuthenticationManager authenticationManager;
    private final PasswordCredentialRepository passwordCredentialRepository;
    private final UserRepository userRepository;
    private final AuthorityRepository authorityRepository;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;

    public AuthService(AuthenticationManager authenticationManager, UserRepository userRepository, PasswordCredentialRepository passwordCredentialRepository, AuthorityRepository authorityRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService, JwtProperties jwtProperties, CaptchaService captchaService) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.authorityRepository = authorityRepository;
        this.passwordCredentialRepository = passwordCredentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
        this.captchaService = captchaService;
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
    @Transactional
    public SignUpResponse register(SignUpRequest signUpRequest, String remoteIp) {
        captchaService.verifyRegistration(signUpRequest.getCaptchaToken(), remoteIp);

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
        user.setCreatedAt(Instant.now());
        user.setAuthority(authority);
        userRepository.save(user);

        //Password Credential
        PasswordCredential credential = new PasswordCredential();
        credential.setHashedPassword(passwordEncoder.encode(signUpRequest.getPassword()));
        credential.setUser(user);
        credential.setCreatedAt(Instant.now());
        passwordCredentialRepository.save(credential);


        return new SignUpResponse(user.getId().toString(), signUpRequest.getEmail(),user.getCreatedAt(),true, "Account registered", "guest");
    }
}

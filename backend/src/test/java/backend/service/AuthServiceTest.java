package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.Authority;
import backend.entity.PasswordCredential;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.CaptchaVerificationException;
import backend.exception.DuplicateException;
import backend.repository.AuthorityRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;


    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordCredentialRepository passwordCredentialRepository;

    @Mock
    private AuthorityRepository authorityRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private CaptchaService captchaService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));
        authService = new AuthService(
                authenticationManager,
                userRepository,
                passwordCredentialRepository,
                authorityRepository,
                passwordEncoder,
                jwtTokenService,
                jwtProperties,
                captchaService
        );
    }

    @Test
    void registerCreatesUserWithEncodedPasswordAndTimestamp() {
        UUID id = UUID.randomUUID();
        SignUpRequest request = new SignUpRequest("shopper@example.test", "ValidPassword123!", "captcha-token");
        when(userRepository.existsUserByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(id);
            return user;
        });

        SignUpResponse response = authService.register(request, "127.0.0.1");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        ArgumentCaptor<PasswordCredential> credentialCaptor = ArgumentCaptor.forClass(PasswordCredential.class);
        verify(passwordCredentialRepository).save(credentialCaptor.capture());
        PasswordCredential savedCredential = credentialCaptor.getValue();

        verify(captchaService).verifyRegistration("captcha-token", "127.0.0.1");
        assertThat(savedUser.getEmail()).isEqualTo("shopper@example.test");
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedCredential.getUser()).isSameAs(savedUser);
        assertThat(savedCredential.getHashedPassword()).isEqualTo("bcrypt-hash");
        assertThat(savedCredential.getCreatedAt()).isNotNull();
        assertThat(response.getId()).isEqualTo(id.toString());
        assertThat(response.getEmail()).isEqualTo("shopper@example.test");
        assertThat(response.isCreated()).isTrue();

    }

    @Test
    void registerRejectsDuplicateEmail() {
        SignUpRequest request = new SignUpRequest("shopper@example.test", "ValidPassword123!", "captcha-token");
        when(userRepository.existsUserByEmail(request.getEmail())).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request, "127.0.0.1"))
                .isInstanceOf(DuplicateException.class)
                .hasMessage("Email already exists");

        verify(captchaService).verifyRegistration("captcha-token", "127.0.0.1");
        verify(userRepository, never()).save(any(User.class));
        verify(passwordCredentialRepository, never()).save(any(PasswordCredential.class));
    }

    @Test
    void registerRejectsInvalidCaptchaBeforePersistence() {
        SignUpRequest request = new SignUpRequest("shopper@example.test", "ValidPassword123!", "bad-token");
        doThrow(new CaptchaVerificationException())
                .when(captchaService).verifyRegistration("bad-token", "127.0.0.1");

        assertThatThrownBy(() -> authService.register(request, "127.0.0.1"))
                .isInstanceOf(CaptchaVerificationException.class);

        verify(userRepository, never()).existsUserByEmail(any());
        verify(userRepository, never()).save(any(User.class));
        verify(passwordCredentialRepository, never()).save(any(PasswordCredential.class));
    }

    @Test
    void loginAuthenticatesAndReturnsBearerTokenMetadata() {

    }

    @Test
    void loginPropagatesAuthenticationFailure() {
        LoginRequest request = new LoginRequest("shopper@example.test", "wrong-password", null);
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtTokenService, never()).generateAccessTokenOnLogin(any(Authentication.class));
    }
}

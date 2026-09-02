package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.JwtProperties;
import backend.config.SecurityProperties;
import backend.config.TwoFactorProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.entity.Authority;
import backend.entity.PasswordCredential;
import backend.entity.Profile;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.CaptchaVerificationException;
import backend.exception.DuplicateException;
import backend.repository.AuthorityRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import backend.security.SecurityUser;
import backend.service.twofactor.TwoFactorChallengeService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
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

    @Mock
    private TwoFactorCredentialRepository twoFactorCredentialRepository;

    @Mock
    private TwoFactorChallengeService twoFactorChallengeService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));
        TwoFactorProperties twoFactorProperties = new TwoFactorProperties();
        twoFactorProperties.setChallengeTtl(Duration.ofSeconds(60));
        SecurityProperties securityProperties = new SecurityProperties();
        securityProperties.setAdmin2faRequired(true);
        authService = new AuthService(
                authenticationManager,
                userRepository,
                passwordCredentialRepository,
                authorityRepository,
                passwordEncoder,
                jwtTokenService,
                jwtProperties,
                captchaService,
                twoFactorCredentialRepository,
                twoFactorChallengeService,
                twoFactorProperties,
                securityProperties
        );
    }

    private static SecurityUser securityUser(UUID id) {
        return securityUser(id, null);
    }

    private static SecurityUser securityUser(UUID id, String firstName) {
        Authority authority = new Authority();
        authority.setRole(Role.USER);
        User user = new User();
        user.setId(id);
        user.setEmail("shopper@gmail.com");
        user.setAuthority(authority);
        if (firstName != null) {
            Profile profile = new Profile();
            profile.setFirstName(firstName);
            user.setProfile(profile);
        }
        return new SecurityUser(user, "bcrypt-hash");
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
    void loginWithoutTwoFactorReturnsBearerTokenAndNoChallenge() {
        UUID userId = UUID.randomUUID();
        LoginRequest request = new LoginRequest("shopper@example.test", "ValidPassword123!");
        Authentication authentication = new UsernamePasswordAuthenticationToken(securityUser(userId), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(jwtTokenService.generateAccessTokenOnLogin(authentication)).thenReturn("access-token");

        LoginResponse response = authService.login(request);

        assertThat(response.isTwoFactorRequired()).isFalse();
        assertThat(response.getChallengeId()).isNull();
        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getId()).isEqualTo(userId.toString());
        assertThat(response.getFirstName()).isNull();
        verify(twoFactorChallengeService, never()).createLoginChallenge(any(UUID.class));
    }

    @Test
    void loginReturnsProfileFirstNameInsteadOfEmail() {
        UUID userId = UUID.randomUUID();
        LoginRequest request = new LoginRequest("shopper@gmail.com", "ValidPassword123!");
        Authentication authentication = new UsernamePasswordAuthenticationToken(securityUser(userId, "Ada"), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(jwtTokenService.generateAccessTokenOnLogin(authentication)).thenReturn("access-token");

        LoginResponse response = authService.login(request);

        assertThat(response.getFirstName()).isEqualTo("Ada");
        assertThat(response.getFirstName()).doesNotContain("@");
    }

    @Test
    void loginWithTwoFactorEnabledReturnsChallengeAndWithholdsToken() {
        UUID userId = UUID.randomUUID();
        LoginRequest request = new LoginRequest("shopper@example.test", "ValidPassword123!");
        Authentication authentication = new UsernamePasswordAuthenticationToken(securityUser(userId), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(true);
        when(twoFactorChallengeService.createLoginChallenge(userId)).thenReturn("challenge-id");

        LoginResponse response = authService.login(request);

        assertThat(response.isTwoFactorRequired()).isTrue();
        assertThat(response.getChallengeId()).isEqualTo("challenge-id");
        assertThat(response.getAccessToken()).isNull();
        verify(jwtTokenService, never()).generateAccessTokenOnLogin(any(Authentication.class));
    }

    @Test
    void loginPropagatesAuthenticationFailure() {
        LoginRequest request = new LoginRequest("shopper@example.test", "wrong-password");
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtTokenService, never()).generateAccessTokenOnLogin(any(Authentication.class));
    }
}

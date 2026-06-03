package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    private AuthorityRepository authorityRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));
        authService = new AuthService(
                authenticationManager,
                userRepository,
                authorityRepository,
                passwordEncoder,
                jwtTokenService,
                jwtProperties
        );
    }

    @Test
    void registerCreatesUserWithEncodedPasswordAndTimestamp() {
        UUID id = UUID.randomUUID();
        SignUpRequest request = new SignUpRequest("shopper@example.test", "ValidPassword123!");
        when(userRepository.existsUserByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(id);
            return user;
        });

        SignUpResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertThat(savedUser.getEmail()).isEqualTo("shopper@example.test");
        assertThat(savedUser.getHashedPassword()).isEqualTo("bcrypt-hash");
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(response.getId()).isEqualTo(id.toString());
        assertThat(response.getEmail()).isEqualTo("shopper@example.test");
        assertThat(response.isCreated()).isTrue();

    }

    @Test
    void registerRejectsDuplicateEmail() {
        SignUpRequest request = new SignUpRequest("shopper@example.test", "ValidPassword123!");
        when(userRepository.existsUserByEmail(request.getEmail())).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateException.class)
                .hasMessage("Email already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginAuthenticatesAndReturnsBearerTokenMetadata() {
        UUID id = UUID.randomUUID();
        LoginRequest request = new LoginRequest("shopper@example.test", "ValidPassword123!");
        Authentication authentication = org.mockito.Mockito.mock(Authentication.class);
        Authority authority = new Authority();
        authority.setRole(Role.USER);
        User user = new User();
        user.setId(id);
        user.setEmail("shopper@example.test");
        user.setAuthority(authority);
        SecurityUser securityUser = new SecurityUser(user);

        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(securityUser);
        when(jwtTokenService.generateAccessTokenOnLogin(authentication)).thenReturn("access-token");

        LoginResponse response = authService.login(request);

        assertThat(response.getId()).isEqualTo(id.toString());
        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(Duration.ofMinutes(15).getSeconds());
        assertThat(response.isStatus()).isTrue();
        assertThat(response.getAuthority()).isEqualTo("USER");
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

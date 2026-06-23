package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.PasswordRecoveryProperties;
import backend.entity.Dimension;
import backend.entity.PasswordCredential;
import backend.entity.PasswordResetToken;
import backend.entity.User;
import backend.exception.CaptchaVerificationException;
import backend.exception.PasswordResetException;
import backend.repository.PasswordCredentialRepository;
import backend.repository.PasswordResetTokenRepository;
import backend.repository.UserRepository;
import backend.dto.login.user.GeneratedPasswordResetToken;
import backend.security.PasswordResetTokenGenerator;
import backend.service.passwordrecovery.PasswordResetEmailService;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordCredentialRepository passwordCredentialRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private PasswordResetTokenGenerator passwordResetTokenGenerator;

    @Mock
    private PasswordResetEmailService passwordResetEmailService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private CaptchaService captchaService;

    private PasswordRecoveryService passwordRecoveryService;

    @BeforeEach
    void setUp() {
        PasswordRecoveryProperties properties = new PasswordRecoveryProperties();
        properties.setResetTokenExpiry(Duration.ofMinutes(30));
        properties.setFrontendResetUrl("http://localhost:5173/reset-password");
        properties.setEmailFrom("no-reply@example.test");
        properties.setEmailSubject("Reset your password");

        passwordRecoveryService = new PasswordRecoveryService(
                userRepository,
                passwordCredentialRepository,
                passwordResetTokenRepository,
                passwordResetTokenGenerator,
                passwordEncoder,
                refreshTokenService,
                properties,
                passwordResetEmailService,
                captchaService
        );
    }

    @Test
    void forgotPasswordCreatesHashedTokenOnlyForLocalPasswordAccount() {
        User user = user("shopper@example.test");
        PasswordCredential credential = new PasswordCredential();
        credential.setUser(user);
        when(userRepository.findUserByEmail("shopper@example.test")).thenReturn(Optional.of(user));
        when(passwordCredentialRepository.findByUserId(user.getId())).thenReturn(Optional.of(credential));
        when(passwordResetTokenGenerator.generate())
                .thenReturn(new GeneratedPasswordResetToken("transport-token", "stored-hash"));
        when(passwordResetTokenGenerator.hashMetadata("127.0.0.1")).thenReturn("ip-hash");
        when(passwordResetTokenGenerator.hashMetadata("JUnit")).thenReturn("ua-hash");

        String message = passwordRecoveryService.requestReset(
                " Shopper@Example.Test ",
                "captcha-token",
                new Dimension.PasswordResetRequestMetadata("127.0.0.1", "JUnit")
        );

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        PasswordResetToken savedToken = tokenCaptor.getValue();

        assertThat(message).isEqualTo(PasswordRecoveryService.FORGOT_PASSWORD_MESSAGE);
        assertThat(savedToken.getUser()).isSameAs(user);
        assertThat(savedToken.getTokenHash()).isEqualTo("stored-hash");
        assertThat(savedToken.getTokenHash()).isNotEqualTo("transport-token");
        assertThat(savedToken.getRequestedIpHash()).isEqualTo("ip-hash");
        assertThat(savedToken.getUserAgentHash()).isEqualTo("ua-hash");
        assertThat(savedToken.getExpiresAt()).isAfter(savedToken.getCreatedAt());
        verify(passwordResetEmailService)
                .sendPasswordResetLink("shopper@example.test", "http://localhost:5173/reset-password?token=transport-token");
        verify(captchaService).verifyForgotPassword("captcha-token", "127.0.0.1");
    }

    @Test
    void forgotPasswordDoesNotCreateTokenForMissingEmail() {
        when(userRepository.findUserByEmail("missing@example.test")).thenReturn(Optional.empty());

        String message = passwordRecoveryService.requestReset(
                "missing@example.test",
                "captcha-token",
                new Dimension.PasswordResetRequestMetadata(null, null)
        );

        assertThat(message).isEqualTo(PasswordRecoveryService.FORGOT_PASSWORD_MESSAGE);
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
        verify(passwordResetEmailService, never()).sendPasswordResetLink(anyString(), anyString());
    }

    @Test
    void forgotPasswordDoesNotCreateTokenForGoogleOnlyUserWithoutPasswordCredential() {
        User user = user("google-only@example.test");
        when(userRepository.findUserByEmail("google-only@example.test")).thenReturn(Optional.of(user));
        when(passwordCredentialRepository.findByUserId(user.getId())).thenReturn(Optional.empty());

        String message = passwordRecoveryService.requestReset(
                "google-only@example.test",
                "captcha-token",
                new Dimension.PasswordResetRequestMetadata(null, null)
        );

        assertThat(message).isEqualTo(PasswordRecoveryService.FORGOT_PASSWORD_MESSAGE);
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
        verify(passwordResetEmailService, never()).sendPasswordResetLink(anyString(), anyString());
    }

    @Test
    void forgotPasswordRejectsInvalidCaptchaBeforeLookup() {
        doThrow(new CaptchaVerificationException())
                .when(captchaService).verifyForgotPassword("bad-token", "127.0.0.1");

        assertThatThrownBy(() -> passwordRecoveryService.requestReset(
                "shopper@example.test",
                "bad-token",
                new Dimension.PasswordResetRequestMetadata("127.0.0.1", "JUnit")
        )).isInstanceOf(CaptchaVerificationException.class);

        verify(userRepository, never()).findUserByEmail(anyString());
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
    }

    @Test
    void resetPasswordWithValidTokenChangesHashMarksTokenUsedAndRevokesRefreshSessions() {
        User user = user("shopper@example.test");
        PasswordCredential credential = new PasswordCredential();
        credential.setUser(user);
        credential.setHashedPassword("old-hash");
        PasswordResetToken token = resetToken(user, Instant.now().plus(Duration.ofMinutes(10)));
        when(passwordResetTokenGenerator.hashTransportToken("transport-token")).thenReturn("stored-hash");
        when(passwordResetTokenRepository.findByTokenHash("stored-hash")).thenReturn(Optional.of(token));
        when(passwordCredentialRepository.findByUserId(user.getId())).thenReturn(Optional.of(credential));
        when(passwordEncoder.encode("NewPassword123!")).thenReturn("new-hash");

        String message = passwordRecoveryService.resetPassword("transport-token", "NewPassword123!");

        assertThat(message).isEqualTo(PasswordRecoveryService.RESET_PASSWORD_MESSAGE);
        assertThat(credential.getHashedPassword()).isEqualTo("new-hash");
        assertThat(token.getUsedAt()).isNotNull();
        verify(passwordCredentialRepository).save(credential);
        verify(passwordResetTokenRepository).save(token);
        verify(refreshTokenService).revokeAllForUser(user.getId());
    }

    @Test
    void resetPasswordRejectsExpiredTokenWithoutChangingPassword() {
        User user = user("shopper@example.test");
        PasswordResetToken token = resetToken(user, Instant.now().minus(Duration.ofMinutes(1)));
        when(passwordResetTokenGenerator.hashTransportToken("transport-token")).thenReturn("stored-hash");
        when(passwordResetTokenRepository.findByTokenHash("stored-hash")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword("transport-token", "NewPassword123!"))
                .isInstanceOf(PasswordResetException.class)
                .hasMessage("Password reset link is invalid or expired");

        verify(passwordEncoder, never()).encode(anyString());
        verify(refreshTokenService, never()).revokeAllForUser(any(UUID.class));
    }

    @Test
    void resetPasswordRejectsUsedTokenWithoutChangingPassword() {
        User user = user("shopper@example.test");
        PasswordResetToken token = resetToken(user, Instant.now().plus(Duration.ofMinutes(10)));
        token.setUsedAt(Instant.now());
        when(passwordResetTokenGenerator.hashTransportToken("transport-token")).thenReturn("stored-hash");
        when(passwordResetTokenRepository.findByTokenHash("stored-hash")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword("transport-token", "NewPassword123!"))
                .isInstanceOf(PasswordResetException.class);

        verify(passwordEncoder, never()).encode(anyString());
        verify(refreshTokenService, never()).revokeAllForUser(any(UUID.class));
    }

    private static User user(String email) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        return user;
    }

    private static PasswordResetToken resetToken(User user, Instant expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash("stored-hash");
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(expiresAt);
        return token;
    }
}

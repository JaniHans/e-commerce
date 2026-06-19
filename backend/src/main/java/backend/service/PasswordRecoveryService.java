package backend.service;

import backend.config.PasswordRecoveryProperties;
import backend.entity.Dimension;
import backend.entity.PasswordCredential;
import backend.entity.PasswordResetToken;
import backend.entity.User;
import backend.exception.PasswordResetException;
import backend.repository.PasswordCredentialRepository;
import backend.repository.PasswordResetTokenRepository;
import backend.repository.UserRepository;
import backend.dto.login.user.GeneratedPasswordResetToken;
import backend.security.PasswordResetTokenGenerator;
import backend.service.passwordrecovery.PasswordResetEmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
public class PasswordRecoveryService {

    public static final String FORGOT_PASSWORD_MESSAGE = "If the account can be recovered, a password reset link will be sent.";
    public static final String RESET_PASSWORD_MESSAGE = "Password reset successful. Please log in with your new password.";

    private final UserRepository userRepository;
    private final PasswordCredentialRepository passwordCredentialRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordResetTokenGenerator passwordResetTokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final PasswordRecoveryProperties passwordRecoveryProperties;
    private final PasswordResetEmailService passwordResetEmailService;

    public PasswordRecoveryService(UserRepository userRepository, PasswordCredentialRepository passwordCredentialRepository, PasswordResetTokenRepository passwordResetTokenRepository, PasswordResetTokenGenerator passwordResetTokenGenerator, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService, PasswordRecoveryProperties passwordRecoveryProperties, PasswordResetEmailService passwordResetEmailService) {
        this.userRepository = userRepository;
        this.passwordCredentialRepository = passwordCredentialRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordResetTokenGenerator = passwordResetTokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.passwordRecoveryProperties = passwordRecoveryProperties;
        this.passwordResetEmailService = passwordResetEmailService;
    }


    @Transactional
    public String requestReset(String email, Dimension.PasswordResetRequestMetadata metadata) {
        String normalizedEmail = normalizeEmail(email);
        Optional<User> optionalUser = userRepository.findUserByEmail(normalizedEmail);
        if (optionalUser.isEmpty()) {
            return FORGOT_PASSWORD_MESSAGE;
        }

        User user = optionalUser.get();
        Optional<PasswordCredential> optionalCredential = passwordCredentialRepository.findByUserId(user.getId());
        if (optionalCredential.isEmpty()) {
            return FORGOT_PASSWORD_MESSAGE;
        }

        GeneratedPasswordResetToken generatedToken = passwordResetTokenGenerator.generate();
        PasswordResetToken resetToken = new PasswordResetToken();
        Instant now = Instant.now();
        resetToken.setUser(user);
        resetToken.setTokenHash(generatedToken.tokenHash());
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plus(passwordRecoveryProperties.getResetTokenExpiry()));
        resetToken.setRequestedIpHash(hashNullable(metadata.ipAddress()));
        resetToken.setUserAgentHash(hashNullable(metadata.userAgent()));
        passwordResetTokenRepository.save(resetToken);

        log.info("Dispatching password reset link to email delivery boundary [impl={}] for userId={}",
                passwordResetEmailService.getClass().getSimpleName(), user.getId());
        passwordResetEmailService.sendPasswordResetLink(user.getEmail(), buildResetLink(generatedToken.transportToken()));
        return FORGOT_PASSWORD_MESSAGE;
    }

    @Transactional
    public String resetPassword(String token, String newPassword) {
        String tokenHash = passwordResetTokenGenerator.hashTransportToken(token);
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(PasswordResetException::invalidOrExpired);
        Instant now = Instant.now();
        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now)) {
            throw PasswordResetException.invalidOrExpired();
        }

        User user = resetToken.getUser();
        PasswordCredential credential = passwordCredentialRepository.findByUserId(user.getId())
                .orElseThrow(PasswordResetException::invalidOrExpired);
        credential.setHashedPassword(passwordEncoder.encode(newPassword));
        passwordCredentialRepository.save(credential);

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        refreshTokenService.revokeAllForUser(user.getId());
        return RESET_PASSWORD_MESSAGE;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return passwordResetTokenGenerator.hashMetadata(value);
    }

    private String buildResetLink(String transportToken) {
        return UriComponentsBuilder
                .fromUriString(passwordRecoveryProperties.getFrontendResetUrl())
                .queryParam("token", transportToken)
                .build()
                .toUriString();
    }
}

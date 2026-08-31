package backend.service.twofactor;

import backend.config.SecurityProperties;
import backend.config.TwoFactorProperties;
import backend.dto.twofactor.TotpSetupResponse;
import backend.entity.TwoFactorCredential;
import backend.entity.User;
import backend.enums.Role;
import backend.enums.TwoFactorType;
import backend.exception.TwoFactorException;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import backend.security.twofactor.TotpService;
import backend.security.twofactor.TwoFactorSecretEncryptor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates TOTP enrollment, confirmation and disabling for an authenticated user.
 * <p>
 * Enrollment creates a pending (disabled) credential whose secret is stored encrypted.
 * Only after the user confirms a first valid code is the credential enabled and a batch
 * of recovery codes issued. Disabling re-authenticates with a current code and clears
 * any outstanding recovery codes.
 * </p>
 */
@Service
public class TwoFactorEnrollmentService {

    private final TwoFactorCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final TotpService totpService;
    private final TwoFactorSecretEncryptor secretEncryptor;
    private final RecoveryCodeService recoveryCodeService;
    private final TwoFactorProperties properties;
    private final SecurityProperties securityProperties;

    public TwoFactorEnrollmentService(
            TwoFactorCredentialRepository credentialRepository,
            UserRepository userRepository,
            TotpService totpService,
            TwoFactorSecretEncryptor secretEncryptor,
            RecoveryCodeService recoveryCodeService,
            TwoFactorProperties properties,
            SecurityProperties securityProperties) {
        this.credentialRepository = credentialRepository;
        this.userRepository = userRepository;
        this.totpService = totpService;
        this.secretEncryptor = secretEncryptor;
        this.recoveryCodeService = recoveryCodeService;
        this.properties = properties;
        this.securityProperties = securityProperties;
    }

    /**
     * Starts (or restarts) TOTP enrollment by minting a fresh, not-yet-enabled secret.
     *
     * @param userId the authenticated user id
     * @return provisioning data for the authenticator app
     * @throws TwoFactorException if TOTP is already enabled for the user
     */
    @Transactional
    public TotpSetupResponse setupTotp(UUID userId) {
        User user = loadUser(userId);
        TwoFactorCredential credential = credentialRepository
                .findByUserIdAndType(userId, TwoFactorType.TOTP)
                .orElseGet(TwoFactorCredential::new);
        if (credential.isEnabled()) {
            throw TwoFactorException.alreadyEnabled();
        }
        String secret = totpService.generateSecret();
        Instant now = Instant.now();
        credential.setUser(user);
        credential.setType(TwoFactorType.TOTP);
        credential.setSecretCiphertext(secretEncryptor.encrypt(secret));
        credential.setEnabled(false);
        credential.setVerifiedAt(null);
        if (credential.getCreatedAt() == null) {
            credential.setCreatedAt(now);
        }
        credential.setUpdatedAt(now);
        credentialRepository.save(credential);
        return new TotpSetupResponse(secret, totpService.buildOtpAuthUri(accountLabel(user), secret), properties.getIssuer());
    }

    /**
     * Confirms enrollment with a first valid code and issues recovery codes.
     *
     * @param userId the authenticated user id
     * @param code the 6-digit code from the authenticator app
     * @return freshly generated recovery codes, to be shown exactly once
     * @throws TwoFactorException if there is no pending setup or the code is invalid
     */
    @Transactional
    public List<String> confirmTotp(UUID userId, String code) {
        TwoFactorCredential credential = credentialRepository
                .findByUserIdAndType(userId, TwoFactorType.TOTP)
                .orElseThrow(TwoFactorException::noPendingSetup);
        if (credential.isEnabled()) {
            throw TwoFactorException.alreadyEnabled();
        }
        String secret = secretEncryptor.decrypt(credential.getSecretCiphertext());
        if (!totpService.verifyCode(secret, code)) {
            throw TwoFactorException.invalidCode();
        }
        Instant now = Instant.now();
        credential.setEnabled(true);
        credential.setVerifiedAt(now);
        credential.setUpdatedAt(now);
        credentialRepository.save(credential);
        return recoveryCodeService.regenerate(credential.getUser());
    }

    /**
     * Reports whether the user currently has an enabled second factor.
     *
     * @param userId the authenticated user id
     * @return {@code true} when an enabled TOTP credential exists
     */
    @Transactional(readOnly = true)
    public boolean isEnabled(UUID userId) {
        return credentialRepository.existsByUserIdAndEnabledTrue(userId);
    }

    /**
     * Disables TOTP after re-authenticating with a current valid code and clears recovery codes.
     *
     * @param userId the authenticated user id
     * @param code the 6-digit code from the authenticator app
     * @throws TwoFactorException if 2FA is not enabled or the code is invalid
     */
    @Transactional
    public void disableTotp(UUID userId, String code) {
        TwoFactorCredential credential = credentialRepository
                .findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP)
                .orElseThrow(TwoFactorException::notEnabled);
        String secret = secretEncryptor.decrypt(credential.getSecretCiphertext());
        if (!totpService.verifyCode(secret, code)) {
            throw TwoFactorException.invalidCode();
        }
        if (isProtectedAdmin(credential.getUser())) {
            throw TwoFactorException.adminCannotDisable();
        }
        Instant now = Instant.now();
        credential.setEnabled(false);
        credential.setDisabledAt(now);
        credential.setUpdatedAt(now);
        credentialRepository.save(credential);
        recoveryCodeService.invalidateAll(userId);
    }

    /**
     * Regenerates recovery codes after re-authenticating with a current valid TOTP code.
     * <p>
     * Invalidates all previously issued (unused) codes, mirroring the enrollment/disable
     * re-authentication requirement: regenerating a recovery mechanism is treated as carefully
     * as enrollment itself.
     * </p>
     *
     * @param userId the authenticated user id
     * @param code the 6-digit code from the authenticator app
     * @return freshly generated recovery codes, to be shown exactly once
     * @throws TwoFactorException if 2FA is not enabled or the code is invalid
     */
    @Transactional
    public List<String> regenerateRecoveryCodes(UUID userId, String code) {
        TwoFactorCredential credential = credentialRepository
                .findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP)
                .orElseThrow(TwoFactorException::notEnabled);
        String secret = secretEncryptor.decrypt(credential.getSecretCiphertext());
        if (!totpService.verifyCode(secret, code)) {
            throw TwoFactorException.invalidCode();
        }
        return recoveryCodeService.regenerate(credential.getUser());
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));
    }

    private boolean isProtectedAdmin(User user) {
        return Boolean.TRUE.equals(securityProperties.getAdmin2faRequired())
                && user != null
                && user.getAuthority() != null
                && user.getAuthority().getRole() == Role.ADMIN;
    }

    private String accountLabel(User user) {
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail();
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return user.getId().toString();
    }
}

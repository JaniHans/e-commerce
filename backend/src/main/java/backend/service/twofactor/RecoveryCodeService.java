package backend.service.twofactor;

import backend.config.TwoFactorProperties;
import backend.entity.TwoFactorRecoveryCode;
import backend.entity.User;
import backend.repository.TwoFactorRecoveryCodeRepository;
import backend.security.twofactor.RecoveryCodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages the lifecycle of single-use two-factor recovery codes.
 * <p>
 * Regenerating codes invalidates any previously issued unused codes. Raw codes are only
 * returned once, at generation time; afterwards only their hashes are retained.
 * </p>
 */
@Service
public class RecoveryCodeService {

    private final TwoFactorRecoveryCodeRepository recoveryCodeRepository;
    private final RecoveryCodeGenerator recoveryCodeGenerator;
    private final TwoFactorProperties properties;

    public RecoveryCodeService(
            TwoFactorRecoveryCodeRepository recoveryCodeRepository,
            RecoveryCodeGenerator recoveryCodeGenerator,
            TwoFactorProperties properties) {
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.recoveryCodeGenerator = recoveryCodeGenerator;
        this.properties = properties;
    }

    /**
     * Replaces any existing recovery codes for the user with a fresh batch.
     *
     * @param user the owning user
     * @return the freshly generated plaintext codes, to be shown to the user exactly once
     */
    @Transactional
    public List<String> regenerate(User user) {
        recoveryCodeRepository.deleteAllForUser(user.getId());
        List<String> plaintextCodes = recoveryCodeGenerator.generate(properties.getRecoveryCodeCount());
        Instant now = Instant.now();
        for (String plaintextCode : plaintextCodes) {
            TwoFactorRecoveryCode recoveryCode = new TwoFactorRecoveryCode();
            recoveryCode.setUser(user);
            recoveryCode.setCodeHash(recoveryCodeGenerator.hash(plaintextCode));
            recoveryCode.setCreatedAt(now);
            recoveryCodeRepository.save(recoveryCode);
        }
        return plaintextCodes;
    }

    /**
     * Invalidates all recovery codes for a user (e.g. when 2FA is disabled).
     *
     * @param userId the owning user id
     */
    @Transactional
    public void invalidateAll(UUID userId) {
        recoveryCodeRepository.deleteAllForUser(userId);
    }

    /**
     * Attempts to consume a recovery code for the given user.
     *
     * @param userId the user attempting recovery
     * @param rawCode the plaintext code supplied by the user
     * @return {@code true} if a matching unused code was found and marked used
     */
    @Transactional
    public boolean consume(UUID userId, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return false;
        }
        String codeHash = recoveryCodeGenerator.hash(rawCode);
        Optional<TwoFactorRecoveryCode> match =
                recoveryCodeRepository.findByUserIdAndCodeHashAndUsedAtIsNull(userId, codeHash);
        if (match.isEmpty()) {
            return false;
        }
        TwoFactorRecoveryCode recoveryCode = match.get();
        recoveryCode.setUsedAt(Instant.now());
        recoveryCodeRepository.save(recoveryCode);
        return true;
    }
}

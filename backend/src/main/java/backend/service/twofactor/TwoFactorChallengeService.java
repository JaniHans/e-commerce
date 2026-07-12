package backend.service.twofactor;

import backend.config.TwoFactorProperties;
import backend.entity.TwoFactorCredential;
import backend.entity.TwoFactorLoginChallenge;
import backend.enums.TwoFactorType;
import backend.exception.TwoFactorChallengeException;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.TwoFactorLoginChallengeRepository;
import backend.security.RefreshTokenGenerator;
import backend.security.twofactor.TotpService;
import backend.security.twofactor.TwoFactorSecretEncryptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns the lifecycle of the short-lived, single-use pending-login challenge used to gate
 * app session issuance behind a verified second factor.
 * <p>
 * The challenge is the server-minted proof that the first factor passed. The verify step
 * resolves the user from the stored challenge hash (never from a client-asserted identity),
 * enforces expiry, single use and a failure ceiling, then verifies the supplied TOTP or
 * recovery code.
 * </p>
 */
@Service
public class TwoFactorChallengeService {

    private static final Logger logger = LoggerFactory.getLogger(TwoFactorChallengeService.class);

    private final TwoFactorLoginChallengeRepository challengeRepository;
    private final TwoFactorCredentialRepository credentialRepository;
    private final TwoFactorSecretEncryptor secretEncryptor;
    private final TotpService totpService;
    private final RecoveryCodeService recoveryCodeService;
    private final TwoFactorProperties properties;

    public TwoFactorChallengeService(
            TwoFactorLoginChallengeRepository challengeRepository,
            TwoFactorCredentialRepository credentialRepository,
            TwoFactorSecretEncryptor secretEncryptor,
            TotpService totpService,
            RecoveryCodeService recoveryCodeService,
            TwoFactorProperties properties) {
        this.challengeRepository = challengeRepository;
        this.credentialRepository = credentialRepository;
        this.secretEncryptor = secretEncryptor;
        this.totpService = totpService;
        this.recoveryCodeService = recoveryCodeService;
        this.properties = properties;
    }

    /**
     * Creates a new pending-login challenge for a user who passed the first factor.
     *
     * @param userId the resolved user id
     * @return the transport challenge id returned to the client (the hash is persisted)
     */
    @Transactional
    public String createLoginChallenge(UUID userId) {
        byte[] raw = RefreshTokenGenerator.refreshToken();
        String challengeId = RefreshTokenGenerator.transportToken(raw);
        Instant now = Instant.now();
        TwoFactorLoginChallenge challenge = new TwoFactorLoginChallenge();
        challenge.setUserId(userId);
        challenge.setChallengeHash(RefreshTokenGenerator.hashToken(raw));
        challenge.setCreatedAt(now);
        challenge.setExpiresAt(now.plus(properties.getChallengeTtl()));
        challenge.setFailureCount(0);
        challengeRepository.save(challenge);
        logger.info("Created pending 2FA login challenge for user {}", userId);
        return challengeId;
    }

    /**
     * Verifies a code against a pending challenge and consumes it on success.
     *
     * @param challengeId the transport challenge id supplied by the client
     * @param code the TOTP or recovery code
     * @return the resolved user id when verification succeeds
     * @throws TwoFactorChallengeException if the challenge is invalid/expired/exhausted or the code is wrong
     */
    @Transactional
    public UUID verifyAndConsume(String challengeId, String code) {
        TwoFactorLoginChallenge challenge = findActiveChallenge(challengeId);
        Instant now = Instant.now();
        if (challenge.getConsumedAt() != null || challenge.getExpiresAt().isBefore(now)) {
            throw TwoFactorChallengeException.invalidChallenge();
        }
        if (challenge.getFailureCount() >= properties.getMaxFailures()) {
            challenge.setConsumedAt(now);
            challengeRepository.save(challenge);
            throw TwoFactorChallengeException.invalidChallenge();
        }
        if (!verifyCode(challenge.getUserId(), code)) {
            challenge.setFailureCount(challenge.getFailureCount() + 1);
            if (challenge.getFailureCount() >= properties.getMaxFailures()) {
                challenge.setConsumedAt(now);
            }
            challengeRepository.save(challenge);
            logger.info("Failed 2FA verification for user {} (failures={})",
                    challenge.getUserId(), challenge.getFailureCount());
            throw TwoFactorChallengeException.invalidCode();
        }
        challenge.setConsumedAt(now);
        challengeRepository.save(challenge);
        logger.info("Successful 2FA verification for user {}", challenge.getUserId());
        return challenge.getUserId();
    }

    private TwoFactorLoginChallenge findActiveChallenge(String challengeId) {
        String challengeHash;
        try {
            challengeHash = RefreshTokenGenerator.hashToken(
                    RefreshTokenGenerator.transportedTokenToBytes(challengeId));
        } catch (IllegalArgumentException exception) {
            throw TwoFactorChallengeException.invalidChallenge();
        }
        return challengeRepository.findByChallengeHash(challengeHash)
                .orElseThrow(TwoFactorChallengeException::invalidChallenge);
    }

    private boolean verifyCode(UUID userId, String code) {
        Optional<TwoFactorCredential> credential =
                credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP);
        if (credential.isPresent()) {
            String secret = secretEncryptor.decrypt(credential.get().getSecretCiphertext());
            if (totpService.verifyCode(secret, code)) {
                return true;
            }
        }
        return recoveryCodeService.consume(userId, code);
    }
}

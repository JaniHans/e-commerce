package backend.service.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.TwoFactorProperties;
import backend.entity.TwoFactorCredential;
import backend.entity.TwoFactorLoginChallenge;
import backend.enums.TwoFactorType;
import backend.exception.TwoFactorException;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.TwoFactorLoginChallengeRepository;
import backend.security.RefreshTokenGenerator;
import backend.security.twofactor.TotpService;
import backend.security.twofactor.TwoFactorSecretEncryptor;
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

@ExtendWith(MockitoExtension.class)
class TwoFactorChallengeServiceTest {

    @Mock
    private TwoFactorLoginChallengeRepository challengeRepository;

    @Mock
    private TwoFactorCredentialRepository credentialRepository;

    @Mock
    private TwoFactorSecretEncryptor secretEncryptor;

    @Mock
    private TotpService totpService;

    @Mock
    private RecoveryCodeService recoveryCodeService;

    private TwoFactorProperties properties;
    private TwoFactorChallengeService challengeService;

    @BeforeEach
    void setUp() {
        properties = new TwoFactorProperties();
        properties.setChallengeTtl(Duration.ofSeconds(60));
        properties.setMaxFailures(5);
        challengeService = new TwoFactorChallengeService(
                challengeRepository, credentialRepository, secretEncryptor, totpService, recoveryCodeService, properties);
    }

    @Test
    void createLoginChallengeStoresHashedCorrelatorAndReturnsTransportId() {
        UUID userId = UUID.randomUUID();

        String challengeId = challengeService.createLoginChallenge(userId);

        ArgumentCaptor<TwoFactorLoginChallenge> captor = ArgumentCaptor.forClass(TwoFactorLoginChallenge.class);
        verify(challengeRepository).save(captor.capture());
        TwoFactorLoginChallenge saved = captor.getValue();
        String expectedHash = RefreshTokenGenerator.hashToken(
                RefreshTokenGenerator.transportedTokenToBytes(challengeId));
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getChallengeHash()).isEqualTo(expectedHash);
        assertThat(saved.getChallengeHash()).isNotEqualTo(challengeId);
        assertThat(saved.getFailureCount()).isZero();
        assertThat(saved.getExpiresAt()).isEqualTo(saved.getCreatedAt().plus(properties.getChallengeTtl()));
    }

    @Test
    void verifyAndConsumeReturnsUserAndConsumesChallengeOnValidTotp() {
        UUID userId = UUID.randomUUID();
        TwoFactorLoginChallenge challenge = activeChallenge(userId);
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(challenge));
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setSecretCiphertext("cipher");
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("secret");
        when(totpService.verifyCode("secret", "123456")).thenReturn(true);

        UUID resolved = challengeService.verifyAndConsume(validTransportId(), "123456");

        assertThat(resolved).isEqualTo(userId);
        assertThat(challenge.getConsumedAt()).isNotNull();
    }

    @Test
    void verifyAndConsumeFallsBackToRecoveryCode() {
        UUID userId = UUID.randomUUID();
        TwoFactorLoginChallenge challenge = activeChallenge(userId);
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(challenge));
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.empty());
        when(recoveryCodeService.consume(eq(userId), eq("ABCDE-FGHIJ"))).thenReturn(true);

        UUID resolved = challengeService.verifyAndConsume(validTransportId(), "ABCDE-FGHIJ");

        assertThat(resolved).isEqualTo(userId);
        assertThat(challenge.getConsumedAt()).isNotNull();
    }

    @Test
    void invalidCodeIncrementsFailureCountAndThrows() {
        UUID userId = UUID.randomUUID();
        TwoFactorLoginChallenge challenge = activeChallenge(userId);
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(challenge));
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.empty());
        when(recoveryCodeService.consume(any(UUID.class), anyString())).thenReturn(false);

        assertThatThrownBy(() -> challengeService.verifyAndConsume(validTransportId(), "000000"))
                .isInstanceOf(TwoFactorException.class);

        assertThat(challenge.getFailureCount()).isEqualTo(1);
        assertThat(challenge.getConsumedAt()).isNull();
    }

    @Test
    void expiredChallengeIsRejected() {
        UUID userId = UUID.randomUUID();
        TwoFactorLoginChallenge challenge = activeChallenge(userId);
        challenge.setExpiresAt(Instant.now().minusSeconds(1));
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> challengeService.verifyAndConsume(validTransportId(), "123456"))
                .isInstanceOf(TwoFactorException.class);
        verify(totpService, never()).verifyCode(anyString(), anyString());
    }

    @Test
    void consumedChallengeCannotBeReused() {
        UUID userId = UUID.randomUUID();
        TwoFactorLoginChallenge challenge = activeChallenge(userId);
        challenge.setConsumedAt(Instant.now().minusSeconds(1));
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> challengeService.verifyAndConsume(validTransportId(), "123456"))
                .isInstanceOf(TwoFactorException.class);
        verify(totpService, never()).verifyCode(anyString(), anyString());
    }

    @Test
    void unknownChallengeIsRejected() {
        when(challengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> challengeService.verifyAndConsume(validTransportId(), "123456"))
                .isInstanceOf(TwoFactorException.class);
    }

    private static TwoFactorLoginChallenge activeChallenge(UUID userId) {
        TwoFactorLoginChallenge challenge = new TwoFactorLoginChallenge();
        challenge.setUserId(userId);
        challenge.setChallengeHash("stored-hash");
        challenge.setCreatedAt(Instant.now());
        challenge.setExpiresAt(Instant.now().plusSeconds(60));
        challenge.setFailureCount(0);
        return challenge;
    }

    private static String validTransportId() {
        return RefreshTokenGenerator.transportToken("a-valid-raw-challenge-token-value".getBytes());
    }
}

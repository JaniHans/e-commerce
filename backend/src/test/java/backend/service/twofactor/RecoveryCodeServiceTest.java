package backend.service.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.TwoFactorProperties;
import backend.entity.TwoFactorRecoveryCode;
import backend.entity.User;
import backend.repository.TwoFactorRecoveryCodeRepository;
import backend.security.twofactor.RecoveryCodeGenerator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecoveryCodeServiceTest {

    @Mock
    private TwoFactorRecoveryCodeRepository recoveryCodeRepository;

    private final RecoveryCodeGenerator recoveryCodeGenerator = new RecoveryCodeGenerator();
    private TwoFactorProperties properties;
    private RecoveryCodeService recoveryCodeService;

    @BeforeEach
    void setUp() {
        properties = new TwoFactorProperties();
        properties.setRecoveryCodeCount(8);
        recoveryCodeService = new RecoveryCodeService(recoveryCodeRepository, recoveryCodeGenerator, properties);
    }

    @Test
    void regenerateClearsExistingCodesAndStoresFreshBatch() {
        User user = new User();
        user.setId(UUID.randomUUID());

        List<String> codes = recoveryCodeService.regenerate(user);

        assertThat(codes).hasSize(8);
        verify(recoveryCodeRepository).deleteAllForUser(user.getId());
        verify(recoveryCodeRepository, times(8)).save(any(TwoFactorRecoveryCode.class));
    }

    @Test
    void consumeMarksMatchingUnusedCodeAsUsed() {
        UUID userId = UUID.randomUUID();
        String rawCode = "ABCDE-FGHIJ";
        TwoFactorRecoveryCode stored = new TwoFactorRecoveryCode();
        when(recoveryCodeRepository.findByUserIdAndCodeHashAndUsedAtIsNull(
                eq(userId), eq(recoveryCodeGenerator.hash(rawCode))))
                .thenReturn(Optional.of(stored));

        boolean consumed = recoveryCodeService.consume(userId, rawCode);

        assertThat(consumed).isTrue();
        assertThat(stored.getUsedAt()).isNotNull();
        verify(recoveryCodeRepository).save(stored);
    }

    @Test
    void consumeReturnsFalseWhenNoMatchingCode() {
        UUID userId = UUID.randomUUID();
        when(recoveryCodeRepository.findByUserIdAndCodeHashAndUsedAtIsNull(any(UUID.class), any(String.class)))
                .thenReturn(Optional.empty());

        assertThat(recoveryCodeService.consume(userId, "ZZZZZ-YYYYY")).isFalse();
    }
}

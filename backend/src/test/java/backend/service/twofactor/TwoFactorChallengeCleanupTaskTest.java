package backend.service.twofactor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.repository.TwoFactorLoginChallengeRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TwoFactorChallengeCleanupTaskTest {

    @Mock
    private TwoFactorLoginChallengeRepository challengeRepository;

    @Test
    void deletesChallengesExpiredBeforeNow() {
        when(challengeRepository.deleteExpired(any(Instant.class))).thenReturn(3);
        TwoFactorChallengeCleanupTask cleanupTask = new TwoFactorChallengeCleanupTask(challengeRepository);

        cleanupTask.deleteExpiredChallenges();

        verify(challengeRepository).deleteExpired(any(Instant.class));
    }
}

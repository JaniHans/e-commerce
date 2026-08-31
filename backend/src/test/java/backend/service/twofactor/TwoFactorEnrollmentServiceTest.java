package backend.service.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.TwoFactorProperties;
import backend.dto.twofactor.TotpSetupResponse;
import backend.entity.TwoFactorCredential;
import backend.entity.User;
import backend.enums.TwoFactorType;
import backend.exception.TwoFactorException;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import backend.security.twofactor.TotpService;
import backend.security.twofactor.TwoFactorSecretEncryptor;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TwoFactorEnrollmentServiceTest {

    @Mock
    private TwoFactorCredentialRepository credentialRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TotpService totpService;

    @Mock
    private TwoFactorSecretEncryptor secretEncryptor;

    @Mock
    private RecoveryCodeService recoveryCodeService;

    private TwoFactorEnrollmentService enrollmentService;

    @BeforeEach
    void setUp() {
        TwoFactorProperties properties = new TwoFactorProperties();
        properties.setIssuer("NaturalMente Amati");
        properties.setRecoveryCodeCount(8);
        enrollmentService = new TwoFactorEnrollmentService(
                credentialRepository,
                userRepository,
                totpService,
                secretEncryptor,
                recoveryCodeService,
                properties,
                new backend.config.SecurityProperties());
    }

    @Test
    void setupCreatesPendingDisabledCredentialWithEncryptedSecret() {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(credentialRepository.findByUserIdAndType(userId, TwoFactorType.TOTP)).thenReturn(Optional.empty());
        when(totpService.generateSecret()).thenReturn("PLAINSECRET");
        when(secretEncryptor.encrypt("PLAINSECRET")).thenReturn("cipher");
        when(totpService.buildOtpAuthUri(anyString(), anyString())).thenReturn("otpauth://totp/x");

        TotpSetupResponse response = enrollmentService.setupTotp(userId);

        assertThat(response.secret()).isEqualTo("PLAINSECRET");
        assertThat(response.otpauthUri()).isEqualTo("otpauth://totp/x");
        ArgumentCaptor<TwoFactorCredential> captor = ArgumentCaptor.forClass(TwoFactorCredential.class);
        verify(credentialRepository).save(captor.capture());
        TwoFactorCredential saved = captor.getValue();
        assertThat(saved.isEnabled()).isFalse();
        assertThat(saved.getSecretCiphertext()).isEqualTo("cipher");
        assertThat(saved.getType()).isEqualTo(TwoFactorType.TOTP);
    }

    @Test
    void confirmEnablesCredentialAndReturnsRecoveryCodesOnValidCode() {
        UUID userId = UUID.randomUUID();
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setUser(userWithId(userId));
        credential.setSecretCiphertext("cipher");
        credential.setEnabled(false);
        when(credentialRepository.findByUserIdAndType(userId, TwoFactorType.TOTP)).thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("PLAINSECRET");
        when(totpService.verifyCode("PLAINSECRET", "123456")).thenReturn(true);
        when(recoveryCodeService.regenerate(credential.getUser())).thenReturn(List.of("A", "B"));

        List<String> codes = enrollmentService.confirmTotp(userId, "123456");

        assertThat(credential.isEnabled()).isTrue();
        assertThat(credential.getVerifiedAt()).isNotNull();
        assertThat(codes).containsExactly("A", "B");
    }

    @Test
    void confirmRejectsInvalidCodeAndLeavesCredentialDisabled() {
        UUID userId = UUID.randomUUID();
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setSecretCiphertext("cipher");
        credential.setEnabled(false);
        when(credentialRepository.findByUserIdAndType(userId, TwoFactorType.TOTP)).thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("PLAINSECRET");
        when(totpService.verifyCode("PLAINSECRET", "000000")).thenReturn(false);

        assertThatThrownBy(() -> enrollmentService.confirmTotp(userId, "000000"))
                .isInstanceOf(TwoFactorException.class);

        assertThat(credential.isEnabled()).isFalse();
        verify(recoveryCodeService, never()).regenerate(any(User.class));
    }

    @Test
    void disableClearsCredentialAndInvalidatesRecoveryCodesOnValidCode() {
        UUID userId = UUID.randomUUID();
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setSecretCiphertext("cipher");
        credential.setEnabled(true);
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("PLAINSECRET");
        when(totpService.verifyCode("PLAINSECRET", "123456")).thenReturn(true);

        enrollmentService.disableTotp(userId, "123456");

        assertThat(credential.isEnabled()).isFalse();
        assertThat(credential.getDisabledAt()).isNotNull();
        verify(recoveryCodeService).invalidateAll(userId);
    }

    @Test
    void regenerateRecoveryCodesReturnsFreshCodesOnValidCode() {
        UUID userId = UUID.randomUUID();
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setUser(userWithId(userId));
        credential.setSecretCiphertext("cipher");
        credential.setEnabled(true);
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("PLAINSECRET");
        when(totpService.verifyCode("PLAINSECRET", "123456")).thenReturn(true);
        when(recoveryCodeService.regenerate(credential.getUser())).thenReturn(List.of("C", "D"));

        List<String> codes = enrollmentService.regenerateRecoveryCodes(userId, "123456");

        assertThat(codes).containsExactly("C", "D");
    }

    @Test
    void regenerateRecoveryCodesRejectsInvalidCode() {
        UUID userId = UUID.randomUUID();
        TwoFactorCredential credential = new TwoFactorCredential();
        credential.setUser(userWithId(userId));
        credential.setSecretCiphertext("cipher");
        credential.setEnabled(true);
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.of(credential));
        when(secretEncryptor.decrypt("cipher")).thenReturn("PLAINSECRET");
        when(totpService.verifyCode("PLAINSECRET", "000000")).thenReturn(false);

        assertThatThrownBy(() -> enrollmentService.regenerateRecoveryCodes(userId, "000000"))
                .isInstanceOf(TwoFactorException.class);

        verify(recoveryCodeService, never()).regenerate(any(User.class));
    }

    @Test
    void regenerateRecoveryCodesRejectsWhenNotEnabled() {
        UUID userId = UUID.randomUUID();
        when(credentialRepository.findByUserIdAndTypeAndEnabledTrue(userId, TwoFactorType.TOTP))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.regenerateRecoveryCodes(userId, "123456"))
                .isInstanceOf(TwoFactorException.class);

        verify(recoveryCodeService, never()).regenerate(any(User.class));
    }

    private static User userWithId(UUID userId) {
        User user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
        return user;
    }
}

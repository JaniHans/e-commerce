package backend.service.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.checkout.ShippingAddressRequest;
import backend.dto.profile.ProfileResponse;
import backend.dto.profile.ProfileUpdateRequest;
import backend.entity.Address;
import backend.entity.PasswordCredential;
import backend.entity.Profile;
import backend.entity.User;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.repository.AddressRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.ProfileRepository;
import backend.repository.UserRepository;
import backend.service.RefreshTokenService;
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
class ProfileServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProfileRepository profileRepository;
    @Mock
    private AddressRepository addressRepository;
    @Mock
    private PasswordCredentialRepository passwordCredentialRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;

    private ProfileService profileService;
    private UUID userId;
    private User user;

    @BeforeEach
    void setUp() {
        profileService = new ProfileService(
                userRepository,
                profileRepository,
                addressRepository,
                passwordCredentialRepository,
                passwordEncoder,
                refreshTokenService);
        userId = UUID.randomUUID();
        user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
    }

    @Test
    void getReturnsEmptyNameAndAddressWhenRowsAreMissing() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ProfileResponse response = profileService.get(userId);

        assertThat(response.email()).isEqualTo("shopper@example.test");
        assertThat(response.firstName()).isEmpty();
        assertThat(response.lastName()).isEmpty();
        assertThat(response.phone()).isEmpty();
        assertThat(response.address().street()).isEmpty();
        assertThat(response.passwordChanged()).isFalse();
    }

    @Test
    void updateCreatesProfileAndAddressAndMapsPostalCodeToZipCode() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(profileRepository.save(any(Profile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(user)).thenReturn(user);

        ProfileResponse response = profileService.update(userId, sampleUpdate("shopper@example.test", null, null));

        ArgumentCaptor<Profile> profileCaptor = ArgumentCaptor.forClass(Profile.class);
        ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
        verify(profileRepository).save(profileCaptor.capture());
        verify(addressRepository).save(addressCaptor.capture());
        assertThat(profileCaptor.getValue().getFirstName()).isEqualTo("Ada");
        assertThat(addressCaptor.getValue().getZipCode()).isEqualTo("10117");
        assertThat(addressCaptor.getValue().getCountry()).isEqualTo("EE");
        assertThat(addressCaptor.getValue().getPhoneNumber()).isEqualTo("+3725550000");
        assertThat(response.firstName()).isEqualTo("Ada");
        assertThat(response.address().postalCode()).isEqualTo("10117");
        assertThat(response.passwordChanged()).isFalse();
        verify(refreshTokenService, never()).revokeAllForUser(any());
    }

    @Test
    void updateRejectsDuplicateEmail() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordCredentialRepository.findByUserId(userId)).thenReturn(Optional.of(credential("hash")));
        when(passwordEncoder.matches("current-secret", "hash")).thenReturn(true);
        when(userRepository.existsUserByEmail("taken@example.test")).thenReturn(true);

        assertThatThrownBy(() -> profileService.update(
                userId, sampleUpdate("taken@example.test", "current-secret", null)))
                .isInstanceOf(DuplicateException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateRejectsWrongCurrentPassword() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordCredentialRepository.findByUserId(userId)).thenReturn(Optional.of(credential("hash")));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> profileService.update(
                userId, sampleUpdate("shopper@example.test", "wrong", "new-secret")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Current password is incorrect");
        verify(refreshTokenService, never()).revokeAllForUser(any());
    }

    @Test
    void updateRejectsPasswordChangeWithoutCredential() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordCredentialRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.update(
                userId, sampleUpdate("shopper@example.test", "anything", "new-secret")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not have a password");
    }

    @Test
    void updateRotatesPasswordAndRevokesRefreshTokens() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        PasswordCredential credential = credential("hash");
        when(passwordCredentialRepository.findByUserId(userId)).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches("current-secret", "hash")).thenReturn(true);
        when(passwordEncoder.encode("new-secret")).thenReturn("new-hash");
        when(profileRepository.save(any(Profile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(user)).thenReturn(user);

        ProfileResponse response = profileService.update(
                userId, sampleUpdate("shopper@example.test", "current-secret", "new-secret"));

        assertThat(credential.getHashedPassword()).isEqualTo("new-hash");
        assertThat(response.passwordChanged()).isTrue();
        verify(refreshTokenService).revokeAllForUser(userId);
    }

    @Test
    void getThrowsWhenUserIsMissing() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.get(userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static ProfileUpdateRequest sampleUpdate(String email, String currentPassword, String newPassword) {
        return new ProfileUpdateRequest(
                email,
                "Ada",
                "Lovelace",
                "+3725550000",
                new ShippingAddressRequest("Narva mnt 1", "Tallinn", "Harju", "10117", "ee"),
                currentPassword,
                newPassword);
    }

    private static PasswordCredential credential(String hash) {
        PasswordCredential credential = new PasswordCredential();
        credential.setHashedPassword(hash);
        return credential;
    }
}

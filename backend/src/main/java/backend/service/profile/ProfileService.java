package backend.service.profile;

import backend.dto.checkout.ShippingAddressRequest;
import backend.dto.checkout.ShippingAddressResponse;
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
import backend.service.checkout.CheckoutAddressRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/**
 * Reads and replaces the authenticated user's profile, saved address, email, and password.
 * <p>
 * Name and address PII is encrypted at rest by {@code EncryptedStringUserType}.
 * Passwords stay BCrypt hashes. The acting user is always the JWT subject.
 * </p>
 */
@Service
public class ProfileService {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);
    private static final int MIN_PASSWORD_LENGTH = 5;
    private static final int MAX_PASSWORD_LENGTH = 64;

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final AddressRepository addressRepository;
    private final PasswordCredentialRepository passwordCredentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    public ProfileService(
            UserRepository userRepository,
            ProfileRepository profileRepository,
            AddressRepository addressRepository,
            PasswordCredentialRepository passwordCredentialRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.addressRepository = addressRepository;
        this.passwordCredentialRepository = passwordCredentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * @param userId JWT subject
     * @return profile with empty strings when name or address rows are missing
     */
    @Transactional(readOnly = true)
    public ProfileResponse get(UUID userId) {
        return toResponse(requireUser(userId), false);
    }

    /**
     * Replaces email, name, phone, saved address, and optionally the password.
     *
     * @param userId  JWT subject
     * @param request validated replacement body
     * @return updated profile; {@code passwordChanged} is true when refresh tokens were revoked
     */
    @Transactional
    public ProfileResponse update(UUID userId, ProfileUpdateRequest request) {
        User user = requireUser(userId);
        boolean passwordChanged = applyEmailAndPassword(user, request);
        applyProfile(user, request);
        applyAddress(user, request);
        userRepository.save(user);
        log.info("Updated profile for userId={}", userId);
        return toResponse(user, passwordChanged);
    }

    private boolean applyEmailAndPassword(User user, ProfileUpdateRequest request) {
        applyEmailChange(user, request);
        return applyPasswordChange(user, request);
    }

    private void applyEmailChange(User user, ProfileUpdateRequest request) {
        String normalized = normalizeEmail(request.email());
        String current = user.getEmail() == null ? "" : normalizeEmail(user.getEmail());
        if (current.equals(normalized)) {
            user.setEmail(normalized);
            return;
        }
        verifyCurrentPassword(user, request.currentPassword());
        if (userRepository.existsUserByEmail(normalized)) {
            throw new DuplicateException("Email already exists");
        }
        user.setEmail(normalized);
    }

    private boolean applyPasswordChange(User user, ProfileUpdateRequest request) {
        String newPassword = request.newPassword();
        if (newPassword == null || newPassword.isBlank()) {
            return false;
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH || newPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("New password must be between 5 and 64 characters");
        }
        PasswordCredential credential = verifyCurrentPassword(user, request.currentPassword());
        credential.setHashedPassword(passwordEncoder.encode(newPassword));
        passwordCredentialRepository.save(credential);
        refreshTokenService.revokeAllForUser(user.getId());
        return true;
    }

    private PasswordCredential verifyCurrentPassword(User user, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException("Current password is required to change email or password");
        }
        PasswordCredential credential = passwordCredentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "This account does not have a password. Sign in with your original provider."));
        if (!passwordEncoder.matches(currentPassword, credential.getHashedPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        return credential;
    }

    private void applyProfile(User user, ProfileUpdateRequest request) {
        Profile profile = user.getProfile();
        if (profile == null) {
            profile = new Profile();
        }
        profile.setFirstName(request.firstName().trim());
        profile.setLastName(request.lastName().trim());
        log.info("PROFILE ID PRESENT {},", profile.getId());
        profileRepository.save(profile);
        user.setProfile(profile);
    }

    private void applyAddress(User user, ProfileUpdateRequest request) {
        Address address = user.getAddress();
        if (address == null) {
            address = new Address();
        }
        ShippingAddressRequest source = request.address();
        address.setStreet(source.street().trim());
        address.setCity(source.city().trim());
        address.setState(blankToNull(source.state()));
        address.setZipCode(source.postalCode().trim());
        address.setCountry(CheckoutAddressRules.normalizeCountry(source.country()));
        address.setPhoneNumber(request.phone().trim());
        addressRepository.save(address);
        user.setAddress(address);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ProfileResponse toResponse(User user, boolean passwordChanged) {
        Profile profile = user.getProfile();
        Address address = user.getAddress();
        return new ProfileResponse(
                nullToEmpty(user.getEmail()),
                profile != null ? nullToEmpty(profile.getFirstName()) : "",
                profile != null ? nullToEmpty(profile.getLastName()) : "",
                address != null ? nullToEmpty(address.getPhoneNumber()) : "",
                toAddressResponse(address),
                passwordChanged);
    }

    private static ShippingAddressResponse toAddressResponse(Address address) {
        if (address == null) {
            return new ShippingAddressResponse("", "", "", "", "");
        }
        return new ShippingAddressResponse(
                nullToEmpty(address.getStreet()),
                nullToEmpty(address.getCity()),
                nullToEmpty(address.getState()),
                nullToEmpty(address.getZipCode()),
                nullToEmpty(address.getCountry()));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

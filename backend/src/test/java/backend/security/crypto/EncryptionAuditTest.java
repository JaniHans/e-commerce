package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.config.OrderDataEncryptionConfig;
import backend.config.TwoFactorProperties;
import backend.entity.Address;
import backend.entity.GuestUser;
import backend.entity.OAuthIdentity;
import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.entity.OrderShippingAddress;
import backend.entity.PasswordCredential;
import backend.entity.PasswordResetToken;
import backend.entity.Payment;
import backend.entity.Profile;
import backend.entity.RefreshToken;
import backend.entity.TwoFactorCredential;
import backend.entity.TwoFactorRecoveryCode;
import backend.entity.User;
import backend.enums.TwoFactorType;
import backend.repository.AddressRepository;
import backend.repository.GuestUserRepository;
import backend.repository.OAuthIdentityRepository;
import backend.repository.OrderRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.PasswordResetTokenRepository;
import backend.repository.ProfileRepository;
import backend.repository.RefreshTokenRepository;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.TwoFactorRecoveryCodeRepository;
import backend.repository.UserRepository;
import backend.security.PasswordResetTokenGenerator;
import backend.security.RefreshTokenGenerator;
import backend.security.twofactor.RecoveryCodeGenerator;
import backend.security.twofactor.TwoFactorSecretEncryptor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Native-SQL audit that sensitive columns are ciphertext or a one-way hash, never
 * recoverable plaintext. User email equality lookup uses a keyed blind-index.
 */
@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import({OrderDataEncryptionConfig.class, SensitiveEmailBackfill.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EncryptionAuditTest {

    private static final String EMAIL = "shopper@example.test";
    private static final String PASSWORD = "correct-horse-battery";
    private static final String TOTP_SECRET = "JBSWY3DPEHPK3PXP";
    private static final String RECOVERY_CODE = "4F2K9-7QX3M";
    private static final String PI_REFERENCE = "pi_test_plaintext";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordCredentialRepository passwordCredentialRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired
    private TwoFactorCredentialRepository twoFactorCredentialRepository;
    @Autowired
    private TwoFactorRecoveryCodeRepository twoFactorRecoveryCodeRepository;
    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private AddressRepository addressRepository;
    @Autowired
    private GuestUserRepository guestUserRepository;
    @Autowired
    private OAuthIdentityRepository oAuthIdentityRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private EmailBlindIndex emailBlindIndex;
    @Autowired
    private SensitiveEmailBackfill sensitiveEmailBackfill;

    @PersistenceContext
    private EntityManager entityManager;

    @AfterAll
    static void restoreNoOpEncryptor() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
    }

    @Test
    void auditedColumnsAreCiphertextOrHashNeverPlaintext() {
        Instant now = Instant.parse("2026-09-02T10:00:00Z");
        User user = persistUser(now);

        assertVersionedCipher("select email from app_user where id = :id", user.getId(), EMAIL);
        assertThat(nativeString("select email_lookup_hash from app_user where id = :id", user.getId()))
                .isEqualTo(emailBlindIndex.hash(EMAIL))
                .doesNotContain(EMAIL);
        assertThat(userRepository.findUserByEmail(" SHOPPER@EXAMPLE.TEST "))
                .contains(user);

        OAuthIdentity identity = new OAuthIdentity();
        identity.setProvider("google");
        identity.setProviderSubject("provider-subject");
        identity.setEmailAtLinkTime(EMAIL);
        identity.setEmailVerified(true);
        identity.setLinkedAt(now);
        identity.setUser(user);
        UUID identityId = oAuthIdentityRepository.saveAndFlush(identity).getId();
        assertVersionedCipher(
                "select email_at_link_time from \"oauth-identity\" where id = :id",
                identityId,
                EMAIL);

        PasswordCredential credential = new PasswordCredential();
        credential.setUser(user);
        credential.setHashedPassword(new BCryptPasswordEncoder().encode(PASSWORD));
        credential.setCreatedAt(now);
        UUID credentialId = passwordCredentialRepository.saveAndFlush(credential).getId();
        String storedPassword = nativeString(
                "select hashed_password from password_credential where id = :id", credentialId);
        assertThat(storedPassword).isNotEqualTo(PASSWORD);
        assertThat(storedPassword).startsWith("$2");

        byte[] refreshBytes = RefreshTokenGenerator.refreshToken();
        String refreshTransport = RefreshTokenGenerator.transportToken(refreshBytes);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setFamilyId(UUID.randomUUID());
        refreshToken.setHashedToken(RefreshTokenGenerator.hashToken(refreshBytes));
        refreshToken.setCreatedAt(now);
        refreshToken.setExpiredAt(now.plusSeconds(3600));
        BigInteger refreshId = refreshTokenRepository.saveAndFlush(refreshToken).getId();
        String storedRefresh = nativeString("select hashed_token from refresh_token where id = :id", refreshId);
        assertThat(storedRefresh).isNotEqualTo(refreshTransport);
        assertThat(storedRefresh).isEqualTo(RefreshTokenGenerator.hashToken(refreshBytes));

        PasswordResetTokenGenerator resetGenerator = new PasswordResetTokenGenerator();
        var generatedReset = resetGenerator.generate();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(generatedReset.tokenHash());
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plusSeconds(900));
        UUID resetId = passwordResetTokenRepository.saveAndFlush(resetToken).getId();
        String storedReset = nativeString("select token_hash from password_reset_token where id = :id", resetId);
        assertThat(storedReset).isNotEqualTo(generatedReset.transportToken());
        assertThat(storedReset).isEqualTo(generatedReset.tokenHash());

        TwoFactorSecretEncryptor totpEncryptor = totpEncryptor();
        TwoFactorCredential totp = new TwoFactorCredential();
        totp.setUser(user);
        totp.setType(TwoFactorType.TOTP);
        totp.setSecretCiphertext(totpEncryptor.encrypt(TOTP_SECRET));
        totp.setEnabled(true);
        totp.setCreatedAt(now);
        UUID totpId = twoFactorCredentialRepository.saveAndFlush(totp).getId();
        String storedTotp = nativeString(
                "select secret_ciphertext from two_factor_credential where id = :id", totpId);
        assertThat(storedTotp).isNotEqualTo(TOTP_SECRET);
        assertThat(totpEncryptor.decrypt(storedTotp)).isEqualTo(TOTP_SECRET);

        RecoveryCodeGenerator recoveryCodeGenerator = new RecoveryCodeGenerator();
        TwoFactorRecoveryCode recoveryCode = new TwoFactorRecoveryCode();
        recoveryCode.setUser(user);
        recoveryCode.setCodeHash(recoveryCodeGenerator.hash(RECOVERY_CODE));
        recoveryCode.setCreatedAt(now);
        UUID recoveryId = twoFactorRecoveryCodeRepository.saveAndFlush(recoveryCode).getId();
        String storedRecovery = nativeString(
                "select code_hash from two_factor_recovery_code where id = :id", recoveryId);
        assertThat(storedRecovery).isNotEqualTo(RECOVERY_CODE);
        assertThat(storedRecovery).isEqualTo(recoveryCodeGenerator.hash(RECOVERY_CODE));

        Profile profile = new Profile();
        profile.setFirstName("Ada");
        profile.setLastName("Lovelace");
        BigInteger profileId = profileRepository.saveAndFlush(profile).getId();
        assertVersionedCipher("select first_name from profile where id = :id", profileId, "Ada");

        Address address = new Address();
        address.setStreet("Narva mnt 1");
        address.setCity("Tallinn");
        address.setState("Harju");
        address.setZipCode("10117");
        address.setCountry("EE");
        address.setPhoneNumber("+3725550000");
        BigInteger addressId = addressRepository.saveAndFlush(address).getId();
        assertVersionedCipher("select street from address where id = :id", addressId, "Narva mnt 1");
        assertVersionedCipher("select phone_number from address where id = :id", addressId, "+3725550000");

        GuestUser guest = new GuestUser();
        guest.setFirstName("Guest");
        guest.setLastName("Shopper");
        guest.setEmail("guest@example.test");
        guest.setCreatedAt(now);
        UUID guestId = guestUserRepository.saveAndFlush(guest).getId();
        assertVersionedCipher("select email from guest_user where id = :id", guestId, "guest@example.test");
        assertVersionedCipher("select first_name from guest_user where id = :id", guestId, "Guest");

        String confirmPlaintext = "guest-confirm-token";
        String confirmHash = RefreshTokenGenerator.hashToken(confirmPlaintext.getBytes(StandardCharsets.UTF_8));
        Order order = persistOrderWithPii(user, now, confirmHash);
        entityManager.clear();

        assertThat(nativeString(
                "select checkout_access_token_hash from customer_order where id = :id", order.getId()))
                .isEqualTo(confirmHash)
                .isNotEqualTo(confirmPlaintext);
        assertVersionedCipher(
                "select email from order_customer_details where order_id = :id",
                order.getId(),
                "buyer@example.test");
        assertVersionedCipher(
                "select street from order_shipping_address where order_id = :id",
                order.getId(),
                "Viru valjak 4");
        assertVersionedCipher(
                "select provider_reference from payment where id = :id",
                order.getPayment().getId(),
                PI_REFERENCE);
    }

    @Test
    void startupBackfillProtectsLegacyUserEmail() {
        User user = persistUser(Instant.parse("2026-09-02T10:00:00Z"));
        entityManager.createNativeQuery("""
                        update app_user
                           set email = :plaintext,
                               email_lookup_hash = null
                         where id = :id
                        """)
                .setParameter("plaintext", EMAIL)
                .setParameter("id", user.getId())
                .executeUpdate();
        entityManager.clear();

        sensitiveEmailBackfill.run(null);

        assertVersionedCipher("select email from app_user where id = :id", user.getId(), EMAIL);
        assertThat(nativeString("select email_lookup_hash from app_user where id = :id", user.getId()))
                .isEqualTo(emailBlindIndex.hash(EMAIL));
    }

    @Test
    void emailBlindIndexEnforcesNormalizedUniqueness() {
        persistUser(Instant.parse("2026-09-02T10:00:00Z"));

        User duplicate = new User();
        duplicate.setUsername("duplicate-shopper");
        duplicate.setEmail("SHOPPER@EXAMPLE.TEST");
        duplicate.setCreatedAt(Instant.parse("2026-09-02T10:01:00Z"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User persistUser(Instant now) {
        User user = new User();
        user.setUsername("audit-shopper");
        user.setEmail(EMAIL);
        user.setCreatedAt(now);
        return userRepository.saveAndFlush(user);
    }

    private Order persistOrderWithPii(User user, Instant now, String confirmHash) {
        Order order = new Order();
        order.setUser(user);
        order.setStatus("pending");
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.setShippingMethod("standard");
        order.setShippingAmount(new BigDecimal("4.90"));
        order.setCheckoutAccessTokenHash(confirmHash);

        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("24.90"));
        payment.setProvider("stripe");
        payment.setStatus("pending");
        payment.setProviderReference(PI_REFERENCE);
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        order.setPayment(payment);

        OrderCustomerDetails details = new OrderCustomerDetails();
        details.setOrder(order);
        details.setEmail("buyer@example.test");
        details.setFirstName("Buyer");
        details.setLastName("Example");
        details.setPhone("+3725551111");
        order.setCustomerDetails(details);

        OrderShippingAddress shipping = new OrderShippingAddress();
        shipping.setOrder(order);
        shipping.setStreet("Viru valjak 4");
        shipping.setCity("Tallinn");
        shipping.setState("Harju");
        shipping.setPostalCode("10111");
        shipping.setCountry("EE");
        shipping.setPhone("+3725551111");
        order.setShippingAddress(shipping);

        return orderRepository.saveAndFlush(order);
    }

    private void assertVersionedCipher(String sql, Object id, String plaintext) {
        String stored = nativeString(sql, id);
        assertThat(stored).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        assertThat(stored).isNotEqualTo(plaintext);
        assertThat(CryptoSupport.decrypt(stored)).isEqualTo(plaintext);
    }

    private String nativeString(String sql, Object id) {
        return (String) entityManager.createNativeQuery(sql)
                .setParameter("id", id)
                .getSingleResult();
    }

    private static TwoFactorSecretEncryptor totpEncryptor() {
        TwoFactorProperties properties = new TwoFactorProperties();
        properties.setEncryptionKey(Base64.getEncoder().encodeToString(new byte[32]));
        return new TwoFactorSecretEncryptor(properties);
    }
}

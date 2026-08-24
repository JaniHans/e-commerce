package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.OrderDataEncryptionConfig;
import backend.entity.Address;
import backend.entity.Profile;
import backend.repository.AddressRepository;
import backend.repository.ProfileRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Persists Profile and Address PII and asserts the JDBC row is versioned ciphertext
 * while the entity field remains plaintext after load.
 */
@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(OrderDataEncryptionConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProfileAddressEncryptionIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private AddressRepository addressRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @AfterAll
    static void restoreNoOpEncryptor() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
    }

    @Test
    void persistedProfileNameIsVersionedCiphertextAndLoadsPlaintext() {
        Profile profile = new Profile();
        profile.setFirstName("Ada");
        profile.setLastName("Lovelace");
        BigInteger id = profileRepository.saveAndFlush(profile).getId();
        entityManager.clear();

        String stored = (String) entityManager.createNativeQuery("select first_name from profile where id = :id")
                .setParameter("id", id)
                .getSingleResult();
        assertThat(stored).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        assertThat(profileRepository.findById(id).orElseThrow().getFirstName()).isEqualTo("Ada");
    }

    @Test
    void persistedAddressIsVersionedCiphertextAndLoadsPlaintext() {
        Address address = new Address();
        address.setStreet("Narva mnt 1");
        address.setCity("Tallinn");
        address.setState("Harju");
        address.setZipCode("10117");
        address.setCountry("EE");
        address.setPhoneNumber("+3725550000");
        BigInteger id = addressRepository.saveAndFlush(address).getId();
        entityManager.clear();

        String stored = (String) entityManager.createNativeQuery("select street from address where id = :id")
                .setParameter("id", id)
                .getSingleResult();
        assertThat(stored).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        Address loaded = addressRepository.findById(id).orElseThrow();
        assertThat(loaded.getStreet()).isEqualTo("Narva mnt 1");
        assertThat(loaded.getZipCode()).isEqualTo("10117");
        assertThat(loaded.getPhoneNumber()).isEqualTo("+3725550000");
    }
}

package backend.security.crypto;

import backend.entity.User;
import backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Encrypts legacy plaintext email rows and populates user email blind indexes.
 * The operation is idempotent and runs after Flyway has added the new lookup column.
 */
@Component
public class SensitiveEmailBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SensitiveEmailBackfill.class);

    private final UserRepository userRepository;
    private final FieldEncryptor fieldEncryptor;
    private final EmailBlindIndex emailBlindIndex;

    @PersistenceContext
    private EntityManager entityManager;

    public SensitiveEmailBackfill(
            UserRepository userRepository,
            FieldEncryptor fieldEncryptor,
            EmailBlindIndex emailBlindIndex) {
        this.userRepository = userRepository;
        this.fieldEncryptor = fieldEncryptor;
        this.emailBlindIndex = emailBlindIndex;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int usersUpdated = backfillUsers();
        int identitiesUpdated = backfillOAuthIdentities();
        if (usersUpdated > 0 || identitiesUpdated > 0) {
            log.info(
                    "Protected legacy email rows [usersUpdated={}, oauthIdentitiesUpdated={}]",
                    usersUpdated,
                    identitiesUpdated);
        }
    }

    private int backfillUsers() {
        List<UserEmailRow> rows = userRepository.findAllByEmailLookupHashIsNull().stream()
                .filter(user -> user.getEmail() != null)
                .map(user -> new UserEmailRow(user.getId(), user.getEmail()))
                .toList();
        entityManager.clear();

        for (UserEmailRow row : rows) {
            entityManager.createNativeQuery("""
                            update app_user
                               set email = :ciphertext,
                                   email_lookup_hash = :lookupHash
                             where id = :id
                               and email_lookup_hash is null
                            """)
                    .setParameter("ciphertext", fieldEncryptor.encrypt(row.email()))
                    .setParameter("lookupHash", emailBlindIndex.hash(row.email()))
                    .setParameter("id", row.id())
                    .executeUpdate();
        }
        return rows.size();
    }

    @SuppressWarnings("unchecked")
    private int backfillOAuthIdentities() {
        List<Object[]> rows = entityManager.createNativeQuery("""
                        select id, email_at_link_time
                          from "oauth-identity"
                         where email_at_link_time is not null
                           and email_at_link_time not like 'v1:%'
                        """)
                .getResultList();

        for (Object[] row : rows) {
            entityManager.createNativeQuery("""
                            update "oauth-identity"
                               set email_at_link_time = :ciphertext
                             where id = :id
                            """)
                    .setParameter("ciphertext", fieldEncryptor.encrypt((String) row[1]))
                    .setParameter("id", row[0])
                    .executeUpdate();
        }
        return rows.size();
    }

    private record UserEmailRow(UUID id, String email) {
    }
}

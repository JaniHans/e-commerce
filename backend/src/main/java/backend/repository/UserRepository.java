package backend.repository;

import backend.entity.User;
import backend.enums.Role;
import backend.security.crypto.EmailBlindIndexSupport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findUserByUsername(String username);
    Optional<User> findByEmailLookupHash(String emailLookupHash);
    boolean existsByEmailLookupHash(String emailLookupHash);
    boolean existsUserByUsername(String identifier);
    List<User> findAllByEmailLookupHashIsNull();

    long countByAuthority_RoleAndDeletedAtIsNull(Role role);

    default Optional<User> findUserByEmail(String email) {
        return findByEmailLookupHash(EmailBlindIndexSupport.hash(email));
    }

    default boolean existsUserByEmail(String email) {
        return existsByEmailLookupHash(EmailBlindIndexSupport.hash(email));
    }
}

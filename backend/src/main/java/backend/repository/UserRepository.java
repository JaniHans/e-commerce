package backend.repository;

import backend.entity.User;
import backend.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findUserByUsername(String username);
    Optional<User> findUserByEmail(String email);
    boolean existsUserByEmail(String identifier);
    boolean existsUserByUsername(String identifier);

    long countByAuthority_RoleAndDeletedAtIsNull(Role role);
}

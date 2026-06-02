package backend.repository;

import backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

// No need for @Repository extension automatically extends as a repository from JPARepository
public interface UserRepository extends JpaRepository<User, UUID> {


    Optional<User> findUserByUsername(String username);
    Optional<User> findUserByEmail(String email);
    boolean existsUserByEmail(String identifier);
    boolean existsUserByUsername(String identifier);
}

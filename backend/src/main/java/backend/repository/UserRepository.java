package backend.repository;

import backend.model.users.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// No need for @Repository extension automatically extends as a repository from JPARepository
public interface UserRepository extends JpaRepository<User, UUID> {


}

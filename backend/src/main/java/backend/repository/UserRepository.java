package backend.repository;

import backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

// No need for @Repository extension automatically extends as a repository from JPARepository
public interface UserRepository extends JpaRepository<User, UUID> {


}

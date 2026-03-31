package backend.repository;

import backend.entity.Users;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// No need for @Repository extension automatically extends as a repository from JPARepository
public interface UserRepository extends JpaRepository<Users, UUID> {


}

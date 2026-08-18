package backend.repository;

import backend.entity.GuestUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GuestUserRepository extends JpaRepository<GuestUser, UUID> {
}

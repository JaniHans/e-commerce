package backend.repository;

import backend.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;

public interface ProfileRepository extends JpaRepository<Profile, BigInteger> {
}

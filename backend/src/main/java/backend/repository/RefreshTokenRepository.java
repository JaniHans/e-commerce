package backend.repository;

import backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigInteger;


public interface RefreshTokenRepository extends JpaRepository<RefreshToken, BigInteger> {


}

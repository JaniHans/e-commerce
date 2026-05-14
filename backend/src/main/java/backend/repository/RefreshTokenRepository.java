package backend.repository;

import backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


public interface RefreshTokenRepository extends JpaRepository<RefreshToken, BigInteger> {

    @Modifying
    @Query("update RefreshToken token set token.isRevoked = true where token.familyId = ?1")
   int revokeAllTokensInThatFamily(UUID family_Id);

    @Query("SELECT h FROM RefreshToken h where h.hashedToken = :hashed_token")
    Optional<RefreshToken> findRefreshTokenByHashedToken(String hashed_token);


    List<RefreshToken> getRefreshTokenByFamilyId(UUID familyId);
}

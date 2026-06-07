package backend.repository;

import backend.entity.OAuthIdentity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, UUID> {

    // OAuth identities are stable by provider plus subject; email is only metadata and can change.
    Optional<OAuthIdentity> findByProviderAndProviderSubject(String provider, String providerSubject);
}

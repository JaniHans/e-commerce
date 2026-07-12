package backend.service;

import backend.entity.Authority;
import backend.entity.OAuthIdentity;
import backend.entity.User;
import backend.enums.Role;
import backend.repository.AuthorityRepository;
import backend.repository.OAuthIdentityRepository;
import backend.repository.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class OAuthAccountService {

    private final OAuthIdentityRepository oAuthIdentityRepository;
    private final UserRepository userRepository;
    private final AuthorityRepository authorityRepository;

    public OAuthAccountService(
            OAuthIdentityRepository oAuthIdentityRepository,
            UserRepository userRepository,
            AuthorityRepository authorityRepository) {
        this.oAuthIdentityRepository = oAuthIdentityRepository;
        this.userRepository = userRepository;
        this.authorityRepository = authorityRepository;
    }

    @Transactional
    public User resolveInternalUser(Authentication authentication) {
        // Spring Security calls the success handler only after validating the OAuth callback.
        // This service translates that external authentication into this app's internal User.
        if (!(authentication instanceof OAuth2AuthenticationToken oAuthToken)) {
            throw new BadCredentialsException("Unsupported OAuth authentication");
        }

        OAuth2User principal = oAuthToken.getPrincipal();
        // Google login is OpenID Connect, so we expect an OidcUser with stable subject and email claims.
        if (!(principal instanceof OidcUser oidcUser)) {
            throw new BadCredentialsException("Unsupported OAuth principal");
        }

        String provider = oAuthToken.getAuthorizedClientRegistrationId();
        String subject = oidcUser.getSubject();

        // provider + subject is the durable external identity key. Do not use email as the lookup key.
        if (provider == null || provider.isBlank() || subject == null || subject.isBlank()) {
            throw new BadCredentialsException("OAuth identity is missing provider or subject");
        }

        Optional<OAuthIdentity> existingIdentity = oAuthIdentityRepository.findByProviderAndProviderSubject(provider, subject);
        if (existingIdentity.isPresent()) {
            return existingIdentity.get().getUser();
        }

        String email = oidcUser.getEmail();
        Boolean emailVerified = oidcUser.getEmailVerified();
        // New OAuth accounts are only created from verified emails to reduce impersonation/linking risk.
        if (email == null || email.isBlank() || !Boolean.TRUE.equals(emailVerified)) {
            throw new BadCredentialsException("OAuth email is not verified");
        }

        // Auto-linking by email alone is unsafe with unknown providers, google oauth is fine.
        Optional<User> existingUser = userRepository.findUserByEmail(email);
        if (existingUser.isPresent()) {
            return existingUser.get();
        }

        // New Google-only users receive the normal application USER role, not Google-specific authorities.
        Authority authority = new Authority();
        authority.setGoogleAuthorized(true);
        authority.setRole(Role.USER);
        authorityRepository.save(authority);

        User user = new User();
        user.setEmail(email);
        user.setCreatedAt(Instant.now());
        user.setAuthority(authority);
        userRepository.save(user);

        // Store the external identity relation so the same Google subject maps back to this internal user.
        OAuthIdentity identity = new OAuthIdentity();
        identity.setProvider(provider);
        identity.setProviderSubject(subject);
        identity.setEmailAtLinkTime(email);
        identity.setEmailVerified(true);
        identity.setLinkedAt(Instant.now());
        identity.setUser(user);
        oAuthIdentityRepository.save(identity);

        user.getIdentities().add(identity);
        return user;
    }
}

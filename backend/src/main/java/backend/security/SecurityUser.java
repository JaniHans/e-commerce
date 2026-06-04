package backend.security;

import backend.entity.User;
import backend.enums.Role;
import lombok.AllArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;


public class SecurityUser implements UserDetails {


    private final User user;
    private final String passwordHash;

    public SecurityUser(User user, String passwordHash) {
        this.user = user;
        this.passwordHash = passwordHash;
    }

    @Override
    public @Nullable String getPassword() {
        return user.getHashedPassword();
    }

    public UUID getId() {
        return user.getId();
    }
    public String getPasswordHash() {
        return passwordHash;
    }
    public Role getRole() {
        return user.getAuthority().getRole();
    }

    @Override
    public String getUsername() {
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return user.getEmail();
    }

    /**
     * Tells Spring Security what is this authenticated user allowed to be considered as ?
     * @return
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.singleton(new SimpleGrantedAuthority(user.getAuthority().getRole().name()));
}

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}

package backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "app_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Size(min = 3, max = 20, message = "Username must be between 3 and 20 characters")
    private String username;

    @Email
    private String email;

    private Instant createdAt;
    private Instant deletedAt;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "user") // user must match the field name of the Order class User object
    private List<Order> orders = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "user")
    private List<OAuthIdentity> identities = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "user") // user must match the field name of the Review class User object
    private List<Review> reviews = new ArrayList<>();

    @OneToOne
    @JoinColumn(name = "profile_id")
    private Profile profile;

    @OneToOne(mappedBy = "user")
    private PasswordCredential passwordCredential;

    @OneToOne
    @JoinColumn(name = "authority_id")
    private Authority authority;

    @OneToOne
    @JoinColumn(name = "address_id")
    private Address address;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "user")
    private List<RefreshToken>  refreshTokens = new ArrayList<>();

}

package backend.entity;

import jakarta.persistence.Column;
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
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "guest_user")
public class GuestUser  {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String firstName;
    private String lastName;

    @Email
    @Column(nullable = false)
    private String email;

    private Instant createdAt;
    private Instant deletedAt;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "guestUser") // user must match the field name of the Order class User object
    private List<Order> orders = new ArrayList<>();

    @OneToOne
    @JoinColumn(name = "authority_id")
// defaults to EAGER fetching , hibernate will load that authority when the user is loaded, either with a join or with an extra select
    private Authority authority;

    @OneToOne
    @JoinColumn(name = "address_id")
    private Address address;
}

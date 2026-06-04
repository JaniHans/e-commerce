package backend.entity;

import backend.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "authority")
public class Authority {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private boolean googleAuthorized = false;

    private Role role; // ADMIN, USER, GUEST_USER

    @OneToOne(mappedBy = "authority") // defaults to EAGER fetching , hibernate will load that authority when the user is loaded, either with a join or with an extra select
    private User user;

    @OneToOne(mappedBy = "authority") // defaults to EAGER fetching , hibernate will load that authority when the user is loaded, either with a join or with an extra select
    private GuestUser guestUser;
}

package backend.entity;

import backend.security.crypto.EncryptedStringUserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "oauth-identity")
public class OAuthIdentity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String provider;
    private String providerSubject;

    @Type(EncryptedStringUserType.class)
    @Column(name = "email_at_link_time", length = 1024)
    private String emailAtLinkTime;

    private boolean emailVerified;
    private Instant linkedAt;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;
}

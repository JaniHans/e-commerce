package backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name = "refresh_token")
public class RefreshToken {


    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private BigInteger id;
    private String hashedToken;
    private boolean isExpired;
    private boolean isRevoked;
    private Instant createdAt;
    private Instant expiredAt;
    private Instant revokedAt;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;
}

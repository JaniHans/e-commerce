package backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.sql.Timestamp;

@Entity
@Getter
@Setter
@Table(name = "refresh_token")
public class RefreshToken {


    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private BigInteger id;
    private String token;
    private boolean isExpired;
    private boolean isRevoked;
    private Timestamp createdAt;
    private Timestamp expiredAt;
    private Timestamp revokedAt;

    @OneToOne(mappedBy = "refreshToken")
    private User user;
}

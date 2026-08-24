package backend.entity;

import backend.security.crypto.EncryptedStringUserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigInteger;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@Table(name = "profile")
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private BigInteger id;

    @NotEmpty(message = "First name must not be empty")
    @Type(EncryptedStringUserType.class)
    @Column(name = "first_name", length = 1024)
    private String firstName;

    @NotEmpty(message = "Last name must not be empty")
    @Type(EncryptedStringUserType.class)
    @Column(name = "last_name", length = 1024)
    private String lastName;

    @DateTimeFormat // check what this means actually
    private LocalDate dob;

    @OneToOne(mappedBy = "profile")
    private User user;
}

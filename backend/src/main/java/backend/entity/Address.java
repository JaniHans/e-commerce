package backend.entity;

import backend.security.crypto.EncryptedStringUserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.math.BigInteger;

@Entity
@Getter
@Setter
@Table(name = "address")
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private BigInteger id;

    @Type(EncryptedStringUserType.class)
    @Column(name = "street", length = 1024)
    private String street;

    @Type(EncryptedStringUserType.class)
    @Column(name = "city", length = 1024)
    private String city;

    @Type(EncryptedStringUserType.class)
    @Column(name = "state", length = 1024)
    private String state;

    @Type(EncryptedStringUserType.class)
    @Column(name = "zip_code", length = 1024)
    private String zipCode;

    @Type(EncryptedStringUserType.class)
    @Column(name = "country", length = 1024)
    private String country;

    @Type(EncryptedStringUserType.class)
    @Column(name = "phone_number", length = 1024)
    private String phoneNumber;

    @OneToOne(mappedBy = "address")
    private User user;

    @OneToOne(mappedBy = "address")
    private GuestUser guestUser;

}

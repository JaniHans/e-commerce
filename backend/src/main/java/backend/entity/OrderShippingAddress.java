package backend.entity;

import backend.security.crypto.EncryptedStringUserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;

/**
 * Shipping address snapshot for one order.
 * <p>
 * Independent from {@code address} / {@code app_user.address_id}. Later profile
 * edits do not change this row.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "order_shipping_address")
public class OrderShippingAddress {

    @Id
    @SequenceGenerator(
            name = "order_shipping_address_id_generator",
            sequenceName = "order_shipping_address_id_seq",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "order_shipping_address_id_generator")
    private BigInteger id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Type(EncryptedStringUserType.class)
    @Column(name = "street", nullable = false, length = 1024)
    private String street;

    @Type(EncryptedStringUserType.class)
    @Column(name = "city", nullable = false, length = 1024)
    private String city;

    @Type(EncryptedStringUserType.class)
    @Column(name = "state", length = 1024)
    private String state;

    @Type(EncryptedStringUserType.class)
    @Column(name = "postal_code", nullable = false, length = 1024)
    private String postalCode;

    @Type(EncryptedStringUserType.class)
    @Column(name = "country", nullable = false, length = 1024)
    private String country;

    @Type(EncryptedStringUserType.class)
    @Column(name = "phone", nullable = false, length = 1024)
    private String phone;
}

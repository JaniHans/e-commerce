package backend.entity;

import backend.security.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;

/**
 * Contact PII snapshot for one order (SC-11.0 "order details").
 * <p>
 * Not used for list filters. Checkout does not copy this into {@code Profile}.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "order_customer_details")
public class OrderCustomerDetails {

    @Id
    @SequenceGenerator(
            name = "order_customer_details_id_generator",
            sequenceName = "order_customer_details_id_seq",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "order_customer_details_id_generator")
    private BigInteger id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "email", nullable = false, length = 1024)
    private String email;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "first_name", nullable = false, length = 1024)
    private String firstName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "last_name", nullable = false, length = 1024)
    private String lastName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone", nullable = false, length = 1024)
    private String phone;
}

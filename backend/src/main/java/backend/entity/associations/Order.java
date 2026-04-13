package backend.entity.associations;

import backend.entity.Product;
import backend.entity.User;
import backend.entity.tables_created_fields.Payment;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "customer_order")
public class Order {
    @Id
    @GeneratedValue()
    private BigInteger id;
    @Id
    private Long orderItem;

    // holds product --> orderItem holds products
    private ArrayList<Product> products = new ArrayList<>();

    // relationship mapping
    @ManyToOne
    @JoinColumn(name = "user_id") // "user_id" --> name of the column, actual value User.id because we reference the user entity
    private User user;
    // raw id only
//     @Column(name = "user_id", nullable = false)
//     private UUID userId;

    @OneToOne
    @JoinColumn(name = "payment_id")
    private Payment payment;


}

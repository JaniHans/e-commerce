package backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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

    // holds cartItem --> orderItem holds products
    @OneToMany(fetch = FetchType.LAZY, mappedBy = "order")
    // If the relationship is bidirectional,
    //  the mappedBy() element must be used to specify the relationship field or property of the entity that is the owner of the relationship.
    private ArrayList<OrderItem> orderItems = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "user_id") // "user_id" --> name of the column, actual value User.id because we reference the user entity
    private User user;

    @ManyToOne
    @JoinColumn(name = "guest_user_id") // "user_id" --> name of the column, actual value User.id because we reference the user entity
    private GuestUser guest_user;

    @OneToOne
    @JoinColumn(name = "payment_id")
    private Payment payment;

}

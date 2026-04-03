package backend.entity.tables_created_fields;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Generated;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "order")
public class Order {
    @Id
    @GeneratedValue()
    private BigInteger id;
    @Id
    private Long orderItem;

    // holds orderItem --> orderItem holds products
    private ArrayList<OrderItem> orderItems = new ArrayList<>();


    @ManyToOne
    @JoinColumn(name = "payment_id")
    private Payment payment;
}

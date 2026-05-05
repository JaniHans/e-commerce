package backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name = "order_item")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO) // what this means and why
    private BigInteger id;

    @NotEmpty
    private String name;

    @NotNull
    @Min(1)
    private long quantity;

    private Instant createdAt;
    private Instant updatedAt;
    private boolean discountApplied;
    private BigDecimal unitPriceAtPurchase;

    @ManyToOne
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne // valid unidirectional relationship with product
    @JoinColumn(name = "product_id") // "product_id" --> name of the column, actual value stored is indeed product.id because we reference the product entity
    private Product product;


}

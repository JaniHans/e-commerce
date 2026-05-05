package backend.entity;

import backend.enums.Size;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;

import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;


@Entity
@Table(name = "product")
@Getter
@Setter
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private BigInteger id;

    @NotEmpty
    private String name;

    private String description;

    @NotNull
    private BigDecimal price;

    @NotNull
    private long stockQuantity;

    @NotEmpty
    private String brand;

    @NotNull
    private int weight; //grams

    @Embedded
    private Dimension dimension;

    private Size size;

    private Instant createdAt;
    private Instant updatedAt;
    private Instant deletedAt;


    @OneToMany(fetch = FetchType.LAZY, mappedBy = "product") // user must match the field name of the Review class User object
    private List<Review> reviews = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "product") // user must match the field name of the Review class User object
    private List<OrderItem> orderItems = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "product") // user must match the field name of the Review class User object
    private List<CartItem> cartItems = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "inventory_id")
    private Inventory inventory;

}

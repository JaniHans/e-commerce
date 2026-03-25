package backend.model.product;

import backend.enums.Size;
import jakarta.persistence.Entity;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;


@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
    private BigDecimal weight; //grams

    @NotNull
    private BigDecimal length; //mm

    @NotNull
    private BigDecimal width; // mm

    @NotNull
    private BigDecimal height; // mm

    private Size size;
}

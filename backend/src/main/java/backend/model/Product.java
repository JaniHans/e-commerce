package backend.model;

import jakarta.persistence.Entity;

import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {

    @Id
    private BigInteger id;
}

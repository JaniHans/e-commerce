package backend.entity.tables_created_fields;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "cart")
public class Cart {
    @Id
    private BigInteger id;

    // holds cart item -> holds products
    @OneToMany(fetch = FetchType.LAZY, mappedBy = "cart")
    private ArrayList<CartItem> cartItems = new ArrayList<>();

}

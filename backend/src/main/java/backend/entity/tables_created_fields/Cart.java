package backend.entity.tables_created_fields;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "cart")
public class Cart {
    @Id
    private Long id;

    // holds cart item -> holds products
    private ArrayList<CartItem> cartItems = new ArrayList<>();

}

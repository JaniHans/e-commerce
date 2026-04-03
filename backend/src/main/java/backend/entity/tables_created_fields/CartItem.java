package backend.entity.tables_created_fields;

import backend.entity.Product;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "cart_item")
public class CartItem {
    @Id
    private Long id;

    private ArrayList<Product> products = new ArrayList<>();

}

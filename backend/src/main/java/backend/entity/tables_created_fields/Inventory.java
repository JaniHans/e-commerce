package backend.entity.tables_created_fields;

import backend.entity.Product;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;

@Entity
@Getter
@Setter
@Table(name = "inventory")
public class Inventory {
    @Id
    private Long id;

    //! Join table, primary keys
    @OneToMany(fetch = FetchType.LAZY, mappedBy = "inventory")
    private ArrayList<Product> products = new ArrayList<>();

}

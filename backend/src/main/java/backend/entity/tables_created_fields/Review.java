package backend.entity.tables_created_fields;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "review")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID userId;

    private Long productId;

    private String comment;
    private Timestamp current_Timestamp;

    @Column(nullable = false)
    private int rating;

    // Foreign key (userId) references User(Userid)
    // Foreign key (product_id) references Products(product_id)
}

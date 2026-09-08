package backend.entity;

import backend.enums.ReviewModerationStatus;
import backend.persistence.ReviewModerationStatusConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.sql.Timestamp;

@Entity
@Getter
@Setter
@Table(name = "review")
public class Review {

    @Id
    @SequenceGenerator(name = "review_id_generator", sequenceName = "review_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "review_id_generator")
    private BigInteger id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;
    @ManyToOne
    @JoinColumn(name = "guest_user_id")
    private GuestUser guestUser;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    private String comment;
    private Timestamp createdAt;

    @Column(nullable = false)
    private int rating;

    @Column(name = "helpful_count", nullable = false)
    private int helpfulCount;

    /**
     * Buyer reviews are public immediately. {@code pending}/{@code rejected} remain
     * valid for admin API transitions; the catalog and rating average read only
     * {@code approved} rows.
     */
    @Convert(converter = ReviewModerationStatusConverter.class)
    @Column(name = "moderation_status", nullable = false)
    private ReviewModerationStatus moderationStatus = ReviewModerationStatus.APPROVED;

    // Foreign key (userId) references User(Userid)
    // Foreign key (product_id) references Products(product_id)
}

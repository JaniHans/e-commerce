package backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.math.BigInteger;
import java.sql.Timestamp;

/**
 * One helpfulness vote cast by one account on one review.
 * The unique constraint is what makes voting idempotent.
 */
@Entity
@Getter
@Setter
@Table(
        name = "review_helpful_vote",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_review_helpful_vote",
                columnNames = {"review_id", "voter_user_id"}))
public class ReviewHelpfulVote {

    @Id
    @SequenceGenerator(
            name = "review_helpful_vote_id_generator",
            sequenceName = "review_helpful_vote_id_seq",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "review_helpful_vote_id_generator")
    private BigInteger id;

    @ManyToOne
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @ManyToOne
    @JoinColumn(name = "voter_user_id", nullable = false)
    private User voterUser;

    @Column(name = "created_at", nullable = false)
    private Timestamp createdAt;
}

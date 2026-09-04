package backend.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.config.OrderDataEncryptionConfig;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.ReviewHelpfulVote;
import backend.entity.User;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(OrderDataEncryptionConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewHelpfulVoteRepository helpfulVoteRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void helpfulSortReturnsTheMostHelpfulReviewFirst() {
        Product product = persistProduct("helpful-sort");
        User author = persistUser("sort-author");
        persistReview(product, author, 5, 1);
        persistReview(product, author, 4, 9);
        persistReview(product, author, 3, 4);

        Page<Review> page = reviewRepository.findByProduct_Id(
                product.getId(),
                PageRequest.of(0, 10, Sort.by(Sort.Order.desc("helpfulCount"), Sort.Order.desc("id"))));

        assertThat(page.getContent())
                .extracting(Review::getHelpfulCount)
                .containsExactly(9, 4, 1);
    }

    @Test
    void helpfulCountDefaultsToZeroSoSortingNeverSeesNull() {
        Product product = persistProduct("default-counter");
        User author = persistUser("default-author");
        Review review = new Review();
        review.setProduct(product);
        review.setUser(author);
        review.setRating(5);
        review.setComment("No counter set");
        review.setCreatedAt(Timestamp.from(Instant.parse("2026-08-01T10:00:00Z")));

        Review saved = reviewRepository.saveAndFlush(review);

        assertThat(saved.getHelpfulCount()).isZero();
    }

    @Test
    void oneAccountCannotVoteTwiceOnTheSameReview() {
        Product product = persistProduct("unique-vote");
        User author = persistUser("vote-author");
        User voter = persistUser("voter");
        Review review = persistReview(product, author, 5, 0);

        helpfulVoteRepository.saveAndFlush(vote(review, voter));

        assertThatThrownBy(() -> helpfulVoteRepository.saveAndFlush(vote(review, voter)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void counterUpdatesAreAtomicAndFlooredAtZero() {
        Product product = persistProduct("counter-math");
        User author = persistUser("counter-author");
        Review review = persistReview(product, author, 5, 0);

        reviewRepository.incrementHelpfulCount(review.getId());
        reviewRepository.incrementHelpfulCount(review.getId());
        assertThat(helpfulCount(review)).isEqualTo(2);

        reviewRepository.decrementHelpfulCount(review.getId());
        reviewRepository.decrementHelpfulCount(review.getId());
        reviewRepository.decrementHelpfulCount(review.getId());
        assertThat(helpfulCount(review)).isZero();
    }

    @Test
    void counterCanBeRebuiltFromTheVoteRows() {
        Product product = persistProduct("rebuildable");
        User author = persistUser("rebuild-author");
        Review review = persistReview(product, author, 5, 0);
        User firstVoter = persistUser("rebuild-voter-1");
        User secondVoter = persistUser("rebuild-voter-2");

        helpfulVoteRepository.saveAndFlush(vote(review, firstVoter));
        reviewRepository.incrementHelpfulCount(review.getId());
        helpfulVoteRepository.saveAndFlush(vote(review, secondVoter));
        reviewRepository.incrementHelpfulCount(review.getId());

        List<BigInteger> votedByFirst =
                helpfulVoteRepository.findVotedReviewIds(firstVoter.getId(), List.of(review.getId()));

        assertThat(votedByFirst).containsExactly(review.getId());
        assertThat(helpfulVoteRepository.count()).isEqualTo(helpfulCount(review));
    }

    @Test
    void reviewedProductIdsAreScopedToTheAskingUser() {
        Product product = persistProduct("scoped");
        User author = persistUser("scoped-author");
        User stranger = persistUser("scoped-stranger");
        persistReview(product, author, 5, 0);

        assertThat(reviewRepository.findReviewedProductIds(author.getId(), List.of(product.getId())))
                .containsExactly(product.getId());
        assertThat(reviewRepository.findReviewedProductIds(stranger.getId(), List.of(product.getId())))
                .isEmpty();
    }

    private int helpfulCount(Review review) {
        return reviewRepository.findHelpfulCountById(review.getId()).orElseThrow();
    }

    private Product persistProduct(String name) {
        Product product = new Product();
        product.setName(name);
        product.setDescription("Review repository fixture");
        product.setPrice(new BigDecimal("19.90"));
        product.setStockQuantity(10);
        product.setBrand("Test");
        product.setWeightGrams(200);
        product.setRatingAvg(BigDecimal.ZERO);
        product.setRatingCount(0);
        product.setCreatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        product.setUpdatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        return productRepository.saveAndFlush(product);
    }

    private User persistUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setCreatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        return userRepository.saveAndFlush(user);
    }

    private Review persistReview(Product product, User author, int rating, int helpfulCount) {
        Review review = new Review();
        review.setProduct(product);
        review.setUser(author);
        review.setRating(rating);
        review.setComment("Rating " + rating);
        review.setHelpfulCount(helpfulCount);
        review.setCreatedAt(Timestamp.from(Instant.parse("2026-08-01T10:00:00Z")));
        return reviewRepository.saveAndFlush(review);
    }

    private static ReviewHelpfulVote vote(Review review, User voter) {
        ReviewHelpfulVote vote = new ReviewHelpfulVote();
        vote.setReview(review);
        vote.setVoterUser(voter);
        vote.setCreatedAt(Timestamp.from(Instant.parse("2026-08-02T10:00:00Z")));
        return vote;
    }
}

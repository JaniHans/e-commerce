package backend.service.review;

import backend.entity.Product;
import backend.enums.ReviewModerationStatus;
import backend.repository.ProductRepository;
import backend.repository.ReviewRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.List;

/**
 * Rebuilds {@code Product.ratingAvg} / {@code ratingCount} from approved reviews only.
 */
@Service
public class ReviewRatingAggregator {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;

    public ReviewRatingAggregator(ReviewRepository reviewRepository, ProductRepository productRepository) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
    }

    /**
     * Recalculates denormalized aggregates for one product from {@code approved} rows.
     *
     * @param product product whose counters are rewritten
     */
    public void rebuild(Product product) {
        List<Integer> ratings = reviewRepository.findRatingsByProductIdAndModerationStatus(
                product.getId(), ReviewModerationStatus.APPROVED);
        if (ratings.isEmpty()) {
            product.setRatingAvg(BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP));
            product.setRatingCount(0);
        } else {
            BigDecimal sum = ratings.stream()
                    .map(BigDecimal::valueOf)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal avg = sum.divide(BigDecimal.valueOf(ratings.size()), 1, RoundingMode.HALF_UP);
            product.setRatingAvg(avg);
            product.setRatingCount(ratings.size());
        }
        productRepository.save(product);
    }

    /**
     * @param productId product whose counters are rewritten
     */
    public void rebuild(BigInteger productId) {
        productRepository.findById(productId).ifPresent(this::rebuild);
    }
}

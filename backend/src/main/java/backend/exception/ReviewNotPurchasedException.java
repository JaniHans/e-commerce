package backend.exception;

/**
 * Raised when an account tries to review a product it has never bought.
 */
public class ReviewNotPurchasedException extends RuntimeException {

    public static final String CODE = "REVIEW_NOT_PURCHASED";

    public ReviewNotPurchasedException() {
        super("You can only review a product you have purchased");
    }
}

package backend.exception;

/**
 * Raised when a category still has referencing products and cannot be soft-deleted.
 */
public class CategoryInUseException extends RuntimeException {

    public static final String CODE = "CATEGORY_IN_USE";

    public CategoryInUseException() {
        super("Category cannot be deleted while products still reference it");
    }
}

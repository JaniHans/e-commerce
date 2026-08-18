package backend.exception;

/**
 * Raised when checkout is attempted with no cart lines.
 */
public class EmptyCartException extends RuntimeException {

    public EmptyCartException(String message) {
        super(message);
    }
}

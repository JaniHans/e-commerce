package backend.exception;

/**
 * Raised when Google Address Validation cannot be reached. Checkout must not
 * silently accept the address.
 */
public class AddressValidationUnavailableException extends RuntimeException {

    public AddressValidationUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public AddressValidationUnavailableException(String message) {
        super(message);
    }
}

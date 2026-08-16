package backend.exception;

import java.util.Map;

/**
 * Raised when syntactic or Google Address Validation rejects a shipping address.
 */
public class AddressValidationRejectedException extends RuntimeException {

    private final Map<String, String> errors;

    public AddressValidationRejectedException(String message, Map<String, String> errors) {
        super(message);
        this.errors = Map.copyOf(errors);
    }

    /**
     * Field-level messages for RFC 9457 {@code errors}.
     *
     * @return immutable map of field path to message
     */
    public Map<String, String> getErrors() {
        return errors;
    }
}

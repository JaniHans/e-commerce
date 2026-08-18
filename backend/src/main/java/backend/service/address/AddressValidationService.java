package backend.service.address;

import backend.dto.checkout.ShippingAddressRequest;

/**
 * Validates a shipping address after syntactic checks.
 * <p>
 * Implementations must not accept an address when the provider is down.
 * </p>
 */
public interface AddressValidationService {

    /**
     * Confirms the address is complete at premise (or better) granularity.
     *
     * @param address already syntactically valid shipping address
     */
    void validate(ShippingAddressRequest address);
}

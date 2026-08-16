package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.ShippingAddressRequest;
import backend.exception.AddressValidationRejectedException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Syntactic shipping rules that run before Google Address Validation.
 */
public final class CheckoutAddressRules {

    private CheckoutAddressRules() {
    }

    /**
     * Rejects missing required fields and countries outside the allow-list.
     *
     * @param request    checkout body
     * @param properties configured countries
     */
    public static void requireSyntacticValid(CheckoutRequest request, CheckoutProperties properties) {
        ShippingAddressRequest address = request.shippingAddress();
        Map<String, String> errors = new LinkedHashMap<>();
        if (address == null) {
            throw new AddressValidationRejectedException(
                    "Address could not be validated",
                    Map.of("shippingAddress", "Shipping address is required"));
        }
        if (!properties.isCountryAllowed(address.country())) {
            errors.put("shippingAddress.country", "Shipping is not available to this country");
        }
        if (!errors.isEmpty()) {
            throw new AddressValidationRejectedException("Address could not be validated", errors);
        }
    }

    /**
     * Normalizes an ISO country code to uppercase.
     *
     * @param country raw form value
     * @return uppercase ISO code
     */
    public static String normalizeCountry(String country) {
        return country == null ? null : country.trim().toUpperCase(Locale.ROOT);
    }
}

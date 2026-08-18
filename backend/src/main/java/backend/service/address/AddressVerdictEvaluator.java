package backend.service.address;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Interprets Google Address Validation {@code verdict} fields.
 *
 * @see <a href="https://developers.google.com/maps/documentation/address-validation/reference/rest/v1/TopLevel/validateAddress">validateAddress</a>
 */
public final class AddressVerdictEvaluator {

    private static final Set<String> PREMISE_OR_BETTER = Set.of("PREMISE", "SUB_PREMISE");

    private AddressVerdictEvaluator() {
    }

    /**
     * Builds field errors when Google rejects the address.
     *
     * @param addressComplete         {@code verdict.addressComplete}
     * @param validationGranularity   {@code verdict.validationGranularity}
     * @return empty map when the address is acceptable
     */
    public static Map<String, String> fieldErrors(Boolean addressComplete, String validationGranularity) {
        Map<String, String> errors = new LinkedHashMap<>();
        boolean complete = Boolean.TRUE.equals(addressComplete);
        boolean premiseOrBetter = validationGranularity != null
                && PREMISE_OR_BETTER.contains(validationGranularity);
        if (!complete) {
            errors.put("shippingAddress", "Address is incomplete");
        }
        if (!premiseOrBetter) {
            errors.put("shippingAddress.street", "Address must resolve to a building (premise)");
        }
        return errors;
    }
}

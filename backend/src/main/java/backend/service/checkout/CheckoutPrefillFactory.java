package backend.service.checkout;

import backend.dto.checkout.CheckoutPrefill;
import backend.dto.checkout.ShippingAddressResponse;
import backend.entity.Address;
import backend.entity.Profile;
import backend.entity.User;

/**
 * Builds checkout form prefill from account data without creating a profile.
 */
public final class CheckoutPrefillFactory {

    private CheckoutPrefillFactory() {
    }

    /**
     * Guest callers get empty fields; signed-in callers get email plus optional profile/address.
     *
     * @param user authenticated user, or {@code null} for guests
     * @return prefill DTO
     */
    public static CheckoutPrefill fromUser(User user) {
        if (user == null) {
            return empty();
        }
        Profile profile = user.getProfile();
        Address address = user.getAddress();
        return new CheckoutPrefill(
                nullToEmpty(user.getEmail()),
                profile != null ? nullToEmpty(profile.getFirstName()) : "",
                profile != null ? nullToEmpty(profile.getLastName()) : "",
                address != null ? nullToEmpty(address.getPhoneNumber()) : "",
                fromAddress(address)
        );
    }

    /**
     * @return all-empty prefill
     */
    public static CheckoutPrefill empty() {
        return new CheckoutPrefill("", "", "", "", emptyAddress());
    }

    private static ShippingAddressResponse fromAddress(Address address) {
        if (address == null) {
            return emptyAddress();
        }
        return new ShippingAddressResponse(
                nullToEmpty(address.getStreet()),
                nullToEmpty(address.getCity()),
                nullToEmpty(address.getState()),
                nullToEmpty(address.getZipCode()),
                nullToEmpty(address.getCountry())
        );
    }

    private static ShippingAddressResponse emptyAddress() {
        return new ShippingAddressResponse("", "", "", "", "");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

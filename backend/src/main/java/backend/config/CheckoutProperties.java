package backend.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checkout shipping prices and ISO country allow-list.
 * <p>
 * Bound from {@code app.checkout.*}. Amounts and countries come from the
 * environment; code does not hardcode prices.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.checkout")
public class CheckoutProperties {

    /** ISO 3166-1 alpha-2 countries accepted for shipping. */
    @NotEmpty
    private List<@NotBlank @Size(min = 2, max = 2) String> allowedCountries = new ArrayList<>();

    /** Standard shipping price added to the merchandise subtotal. */
    @NotNull
    @DecimalMin("0.00")
    private BigDecimal shippingStandardAmount;

    /** Express shipping price added to the merchandise subtotal. */
    @NotNull
    @DecimalMin("0.00")
    private BigDecimal shippingExpressAmount;

    /**
     * How long a pending order may hold stock before the expiry worker cancels it.
     */
    @NotNull
    private Duration pendingTtl = Duration.ofMinutes(30);

    /** How often the pending-order expiry worker runs. */
    @NotNull
    private Duration expiryInterval = Duration.ofMinutes(5);

    /** HttpOnly cookie that carries the guest checkout access token. */
    @NotBlank
    private String guestOrderCookieName;

    /** How many days the guest checkout access cookie remains valid. */
    @NotNull
    @Min(1)
    private Integer guestOrderTtlDays;

    /** Cookie Secure flag. False for local HTTP; true behind HTTPS. */
    @NotNull
    private Boolean guestOrderCookieSecure;

    /**
     * @param countryCode ISO country from the form (any case)
     * @return {@code true} when the country is on the allow-list
     */
    public boolean isCountryAllowed(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) {
            return false;
        }
        String normalized = countryCode.trim().toUpperCase(Locale.ROOT);
        return allowedCountries.stream()
                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                .anyMatch(normalized::equals);
    }

    /**
     * Resolves the configured price for a shipping method code.
     *
     * @param shippingMethod {@code standard} or {@code express}
     * @return configured amount
     * @throws IllegalArgumentException when the method is unknown
     */
    public BigDecimal amountFor(String shippingMethod) {
        if ("standard".equalsIgnoreCase(shippingMethod)) {
            return shippingStandardAmount;
        }
        if ("express".equalsIgnoreCase(shippingMethod)) {
            return shippingExpressAmount;
        }
        throw new IllegalArgumentException("Unknown shipping method");
    }

    @AssertTrue(message = "app.checkout.allowed-countries must contain ISO 3166-1 alpha-2 codes")
    public boolean isAllowedCountriesIso2() {
        return allowedCountries.stream().allMatch(code -> code != null && code.trim().length() == 2);
    }
}

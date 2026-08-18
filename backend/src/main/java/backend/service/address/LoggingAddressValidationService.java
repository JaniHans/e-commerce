package backend.service.address;

import backend.dto.checkout.ShippingAddressRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Used when {@code ADDRESS_VALIDATION_ENABLED=false}.
 * <p>
 * Relies on checkout syntactic validation only. Does not call Google and does
 * not log street, city, or other PII.
 * </p>
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.address-validation", name = "enabled", havingValue = "false", matchIfMissing = true)
public class LoggingAddressValidationService implements AddressValidationService {

    @Override
    public void validate(ShippingAddressRequest address) {
        log.info("Google Address Validation skipped (app.address-validation.enabled=false)");
    }
}

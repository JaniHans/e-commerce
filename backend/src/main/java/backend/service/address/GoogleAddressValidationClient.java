package backend.service.address;

import backend.config.AddressValidationProperties;
import backend.dto.checkout.ShippingAddressRequest;
import backend.exception.AddressValidationRejectedException;
import backend.exception.AddressValidationUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/**
 * Calls Google Address Validation over {@link RestClient}.
 * <p>
 * API key is sent as {@code X-Goog-Api-Key} so request URLs can be logged
 * without leaking the secret. Timeouts come from configuration.
 * </p>
 *
 * @see <a href="https://developers.google.com/maps/documentation/address-validation/overview">Address Validation overview</a>
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.address-validation", name = "enabled", havingValue = "true")
public class GoogleAddressValidationClient implements AddressValidationService {

    private final RestClient restClient;
    private final AddressValidationProperties properties;

    public GoogleAddressValidationClient(RestClient addressValidationRestClient, AddressValidationProperties properties) {
        this.restClient = addressValidationRestClient;
        this.properties = properties;
    }

    @Override
    public void validate(ShippingAddressRequest address) {
        GoogleValidateAddressResponse response = invoke(address);
        if (response == null || response.result() == null || response.result().verdict() == null) {
            throw new AddressValidationUnavailableException("Address validation service unavailable");
        }
        GoogleVerdict verdict = response.result().verdict();
        Map<String, String> errors = AddressVerdictEvaluator.fieldErrors(
                verdict.addressComplete(),
                verdict.validationGranularity());
        if (!errors.isEmpty()) {
            throw new AddressValidationRejectedException("Address could not be validated", errors);
        }
    }

    private GoogleValidateAddressResponse invoke(ShippingAddressRequest address) {
        try {
            return restClient.post()
                    .uri(properties.getBaseUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Goog-Api-Key", properties.getApiKey())
                    .body(toRequest(address))
                    .retrieve()
                    .body(GoogleValidateAddressResponse.class);
        } catch (RestClientException ex) {
            log.warn("Google Address Validation request failed");
            throw new AddressValidationUnavailableException("Address validation service unavailable", ex);
        }
    }

    private static GoogleValidateAddressRequest toRequest(ShippingAddressRequest address) {
        GooglePostalAddress postal = new GooglePostalAddress(
                address.country(),
                address.city(),
                address.state(),
                address.postalCode(),
                List.of(address.street())
        );
        return new GoogleValidateAddressRequest(postal);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record GoogleValidateAddressRequest(GooglePostalAddress address) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record GooglePostalAddress(
            String regionCode,
            String locality,
            String administrativeArea,
            String postalCode,
            List<String> addressLines
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleValidateAddressResponse(GoogleValidationResult result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleValidationResult(GoogleVerdict verdict) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleVerdict(Boolean addressComplete, String validationGranularity) {
    }
}

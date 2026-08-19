package backend.config;

import com.stripe.StripeClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

/**
 * Checkout and Address Validation beans.
 */
@Configuration
@EnableConfigurationProperties({
        CheckoutProperties.class,
        AddressValidationProperties.class,
        StripeProperties.class,
        OrderConfirmationProperties.class
})
public class CheckoutConfig {

    /**
     * HTTP client used only when Google Address Validation is enabled.
     *
     * @param properties timeouts and base URL
     * @return RestClient with connect/read timeouts
     */
    @Bean
    @ConditionalOnProperty(prefix = "app.address-validation", name = "enabled", havingValue = "true")
    public RestClient addressValidationRestClient(AddressValidationProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.getReadTimeout());
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * Stripe SDK client. Timeouts are applied per request in {@code StripePaymentClientImpl}.
     *
     * @param properties secret key from env
     * @return Stripe client
     */
    @Bean
    public StripeClient stripeClient(StripeProperties properties) {
        return StripeClient.builder()
                .setApiKey(properties.getSecretKey())
                .build();
    }
}

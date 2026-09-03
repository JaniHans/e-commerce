package backend.security;

import backend.config.RateLimitProperties;

import java.time.Duration;

/**
 * Shared {@link RateLimitProperties} fixtures for filter tests.
 */
final class RateLimitTestSupport {

    private RateLimitTestSupport() {
    }

    static RateLimitProperties properties(
            long capacity,
            Duration refillPeriod) {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setEnabled(true);
        properties.setAuth(bucket(capacity, refillPeriod));
        properties.setContact(bucket(capacity, refillPeriod));
        properties.setSuggestions(bucket(capacity, refillPeriod));
        properties.setCatalog(bucket(capacity, refillPeriod));
        properties.setWrite(bucket(capacity, refillPeriod));
        return properties;
    }

    static RateLimitProperties.BucketSpec bucket(long capacity, Duration refillPeriod) {
        RateLimitProperties.BucketSpec spec = new RateLimitProperties.BucketSpec();
        spec.setCapacity(capacity);
        spec.setRefillTokens(capacity);
        spec.setRefillPeriod(refillPeriod);
        return spec;
    }
}

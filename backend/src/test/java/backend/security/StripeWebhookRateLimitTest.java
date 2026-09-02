package backend.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class StripeWebhookRateLimitTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        RateLimitFilter filter = new RateLimitFilter(
                RateLimitTestSupport.properties(1, Duration.ofHours(1)),
                new JsonMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(new RateLimitFilterTest.StubApiController())
                .addFilters(filter)
                .build();
    }

    @Test
    void stripeWebhookIsNotThrottledWhileAuthIs() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/payments/webhooks/stripe").with(request -> {
                        request.setRemoteAddr("198.51.100.8");
                        return request;
                    }))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("198.51.100.8");
                    return request;
                }))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("198.51.100.8");
                    return request;
                }))
                .andExpect(status().isTooManyRequests());
    }
}

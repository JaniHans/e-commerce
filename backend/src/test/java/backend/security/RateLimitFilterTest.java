package backend.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;
import backend.config.RateLimitProperties;

class RateLimitFilterTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        RateLimitFilter filter = new RateLimitFilter(
                RateLimitTestSupport.properties(1, Duration.ofHours(1)),
                new JsonMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(new StubApiController())
                .addFilters(filter)
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void firstRequestIsAllowedAndSecondOnSameAddressReturns429() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.10");
                    return request;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.10");
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.title").value("Too many requests"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.retryAfter").exists());
    }

    @Test
    void refillRestoresAccess() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                RateLimitTestSupport.properties(1, Duration.ofMillis(200)),
                new JsonMapper());
        MockMvc refillMvc = MockMvcBuilders.standaloneSetup(new StubApiController())
                .addFilters(filter)
                .build();

        refillMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.11");
                    return request;
                }))
                .andExpect(status().isOk());
        refillMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.11");
                    return request;
                }))
                .andExpect(status().isTooManyRequests());

        Thread.sleep(250);

        refillMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.11");
                    return request;
                }))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedWriteAndAnonymousWriteUseSeparateKeys() throws Exception {
        UUID userId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(jwtAuth(userId));

        mockMvc.perform(post("/api/profile").with(request -> {
                    request.setRemoteAddr("203.0.113.12");
                    return request;
                }))
                .andExpect(status().isOk());

        SecurityContextHolder.clearContext();

        mockMvc.perform(post("/api/profile").with(request -> {
                    request.setRemoteAddr("203.0.113.12");
                    return request;
                }))
                .andExpect(status().isOk());
    }

    @Test
    void exhaustingOneAddressDoesNotBlockAnother() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.13");
                    return request;
                }))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.13");
                    return request;
                }))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.14");
                    return request;
                }))
                .andExpect(status().isOk());
    }

    @Test
    void optionsRequestsAreNotCounted() throws Exception {
        mockMvc.perform(options("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.15");
                    return request;
                }))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getStatus())
                        .isNotEqualTo(429));
        mockMvc.perform(options("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.15");
                    return request;
                }))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getStatus())
                        .isNotEqualTo(429));
        mockMvc.perform(post("/api/auth/login").with(request -> {
                    request.setRemoteAddr("203.0.113.15");
                    return request;
                }))
                .andExpect(status().isOk());
    }

    @Test
    void spoofedForwardedForFromUntrustedPeerDoesNotMintANewBucket() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.1")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.20");
                            return request;
                        }))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.2")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.20");
                            return request;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void trustedProxyUsesForwardedClientAddressAsTheBucketKey() throws Exception {
        RateLimitProperties properties = RateLimitTestSupport.properties(1, Duration.ofHours(1));
        properties.setTrustedProxies("10.0.0.1");
        MockMvc trustedMvc = MockMvcBuilders.standaloneSetup(new StubApiController())
                .addFilters(new RateLimitFilter(properties, new JsonMapper()))
                .build();

        trustedMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.10")
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.1");
                            return request;
                        }))
                .andExpect(status().isOk());
        trustedMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.11")
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.1");
                            return request;
                        }))
                .andExpect(status().isOk());
        trustedMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.10")
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.1");
                            return request;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void catalogReadsUseTheCatalogBucket() throws Exception {
        mockMvc.perform(get("/api/products").with(request -> {
                    request.setRemoteAddr("203.0.113.16");
                    return request;
                }))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products").with(request -> {
                    request.setRemoteAddr("203.0.113.16");
                    return request;
                }))
                .andExpect(status().isTooManyRequests());
    }

    private static JwtAuthenticationToken jwtAuth(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(userId.toString())
                .claim("Role", "USER")
                .build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("USER")));
    }

    @RestController
    static class StubApiController {

        @PostMapping("/api/auth/login")
        String login() {
            return "ok";
        }

        @PostMapping("/api/profile")
        String profile() {
            return "ok";
        }

        @GetMapping("/api/products")
        String products() {
            return "ok";
        }

        @PostMapping("/api/payments/webhooks/stripe")
        String stripe() {
            return "ok";
        }
    }
}

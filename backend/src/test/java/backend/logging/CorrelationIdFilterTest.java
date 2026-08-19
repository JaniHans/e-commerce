package backend.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class CorrelationIdFilterTest {

    @Test
    void echoesProvidedCorrelationId() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PingController())
                .addFilters(new CorrelationIdFilter())
                .build();

        mockMvc.perform(get("/ping").header(CorrelationIdFilter.HEADER_NAME, "corr-123"))
                .andExpect(status().isOk())
                .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, "corr-123"));
    }

    @Test
    void generatesCorrelationIdWhenMissing() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PingController())
                .addFilters(new CorrelationIdFilter())
                .build();

        String generated = mockMvc.perform(get("/ping"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader(CorrelationIdFilter.HEADER_NAME);
        assertThat(generated).isNotBlank();
    }

    @Test
    void resolveCorrelationIdRejectsBlankAndOverlongValues() {
        assertThat(CorrelationIdFilter.resolveCorrelationId(null)).isNotBlank();
        assertThat(CorrelationIdFilter.resolveCorrelationId("  ")).isNotBlank();
        assertThat(CorrelationIdFilter.resolveCorrelationId("ok")).isEqualTo("ok");
        assertThat(CorrelationIdFilter.resolveCorrelationId("x".repeat(129))).isNotEqualTo("x".repeat(129));
    }

    @RestController
    static class PingController {
        @GetMapping("/ping")
        String ping() {
            return "ok";
        }
    }
}

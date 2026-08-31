package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.admin.AdminUserDetailResponse;
import backend.dto.admin.AdminUserListResponse;
import backend.dto.admin.AdminUserSummaryResponse;
import backend.exception.GlobalExceptionHandler;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.admin.AdminUserCommandService;
import backend.service.admin.AdminUserQueryService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AdminUserControllerTest {

    private AdminUserQueryService queryService;
    private AdminUserCommandService commandService;
    private AuthenticatedUserIdResolver userIdResolver;
    private MockMvc mockMvc;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        queryService = org.mockito.Mockito.mock(AdminUserQueryService.class);
        commandService = org.mockito.Mockito.mock(AdminUserCommandService.class);
        userIdResolver = org.mockito.Mockito.mock(AuthenticatedUserIdResolver.class);
        actorId = UUID.randomUUID();
        when(userIdResolver.findCurrentUserId()).thenReturn(Optional.of(actorId));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AdminUserController(queryService, commandService, userIdResolver))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void listReturnsNoStoreAndSummaries() throws Exception {
        UUID userId = UUID.randomUUID();
        when(queryService.list(eq(null), eq(null), eq(0), eq(20))).thenReturn(
                new AdminUserListResponse(List.of(new AdminUserSummaryResponse(
                        userId, "shopper@example.test", "shopper", "USER",
                        Instant.parse("2026-08-01T10:00:00Z"), true)), 0, 20, 1, 1));

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.items[0].email").value("shopper@example.test"))
                .andExpect(jsonPath("$.items[0].role").value("USER"));
    }

    @Test
    void unknownRoleFilterReturns400() throws Exception {
        when(queryService.list(eq("nope"), eq(null), anyInt(), anyInt()))
                .thenThrow(new IllegalArgumentException("Unknown role"));

        mockMvc.perform(get("/api/admin/users").param("role", "nope"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchWithBlankRoleReturns400() throws Exception {
        mockMvc.perform(patch("/api/admin/users/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailDelegatesToQueryService() throws Exception {
        UUID userId = UUID.randomUUID();
        when(queryService.get(actorId, userId)).thenReturn(new AdminUserDetailResponse(
                userId, "shopper@example.test", "shopper", "USER",
                Instant.parse("2026-08-01T10:00:00Z"), null, true, false));

        mockMvc.perform(get("/api/admin/users/" + userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("shopper@example.test"));
    }
}

package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.admin.AdminUserListResponse;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.admin.AdminUserCommandService;
import backend.service.admin.AdminUserQueryService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * URL-level access for {@code /api/admin/users}: anonymous 401, {@code USER} 403, {@code ADMIN} 200.
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = AdminUserControllerSecurityTest.TestConfig.class)
class AdminUserControllerSecurityTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private AdminUserQueryService adminUserQueryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void anonymousCallerIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "USER")
    void shopperIsForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void adminIsAllowed() throws Exception {
        when(adminUserQueryService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(new AdminUserListResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk());
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        AdminUserQueryService adminUserQueryService() {
            return Mockito.mock(AdminUserQueryService.class);
        }

        @Bean
        AdminUserCommandService adminUserCommandService() {
            return Mockito.mock(AdminUserCommandService.class);
        }

        @Bean
        AuthenticatedUserIdResolver authenticatedUserIdResolver() {
            return Mockito.mock(AuthenticatedUserIdResolver.class);
        }

        @Bean
        AdminUserController adminUserController(
                AdminUserQueryService adminUserQueryService,
                AdminUserCommandService adminUserCommandService,
                AuthenticatedUserIdResolver authenticatedUserIdResolver) {
            return new AdminUserController(
                    adminUserQueryService, adminUserCommandService, authenticatedUserIdResolver);
        }

        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/api/admin/**").hasAuthority("ADMIN")
                            .anyRequest().authenticated())
                    .exceptionHandling(ex -> ex
                            .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .build();
        }
    }
}

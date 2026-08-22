package backend.config;

import lombok.AllArgsConstructor;
import backend.security.oauth.OAuth2LoginFailureHandler;
import backend.security.oauth.OAuth2LoginSuccessHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;



@Configuration
@EnableWebSecurity
@AllArgsConstructor
@EnableConfigurationProperties({JwtProperties.class, OAuthLoginProperties.class, PasswordRecoveryProperties.class, CaptchaProperties.class, TwoFactorProperties.class, MediaStorageProperties.class, CartProperties.class, CorsProperties.class})
public class SecurityConfig {

    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
    private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;
    private final CorsProperties corsProperties;

    @Bean
    public SecurityFilterChain appSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> {
                    // OAuth start and callback endpoints are handled by Spring Security filters, not controllers.
                    auth.requestMatchers(
                            "/api/auth/login",
                            // Gated by the single-use challenge id, not by an app JWT, so it must be permitAll.
                            "/api/auth/2fa/verify",
                            "/api/auth/register",
                            "/api/auth/refresh",
                            "/api/auth/password/forgot",
                            "/api/auth/password/reset",
                            "/api/cart",
                            "/api/cart/**",
                            "/api/checkout",
                            "/api/checkout/**",
                            "/oauth2/**",
                            "/login/oauth2/**"
                    ).permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll();
                    auth.requestMatchers("/api/admin/**").hasAuthority("ADMIN");
                    // 2FA enrollment/management requires a fully authenticated app session (USER or ADMIN).
                    auth.requestMatchers("/api/account/2fa/**").hasAnyAuthority("USER", "ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/payments/webhooks/stripe").permitAll();
                    auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    auth.requestMatchers("/api/profile", "/api/profile/**", "/api/orders/**", "/api/payments/**", "/api/address/**").hasAuthority("USER");
                    auth.anyRequest().authenticated();
                })
                .oauth2Login(oauth2 -> oauth2
                        // Success handler bridges Google identity into the app refresh-cookie session model.
                        .successHandler(oAuth2LoginSuccessHandler)
                        // Failure handler redirects to React without exposing sensitive provider errors.
                        .failureHandler(oAuth2LoginFailureHandler))
                .oauth2ResourceServer(configure ->
                        configure.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
    }
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
        grantedAuthoritiesConverter.setAuthoritiesClaimName("Role");
        grantedAuthoritiesConverter.setAuthorityPrefix("");
        JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
        return jwtAuthenticationConverter;
    }

    @Bean
    public PasswordEncoder passwordHashing() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider authenticationProvider = new DaoAuthenticationProvider(userDetailsService);
        authenticationProvider.setPasswordEncoder(passwordEncoder);

        return new ProviderManager(authenticationProvider);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsProperties.getAllowedOrigins());
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

}

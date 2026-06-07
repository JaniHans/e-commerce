# Circular Reference Report

Date: 2026-06-07

Scope: backend Spring Boot startup from `backend` directory, focused on the OAuth/security implementation and application-context bean cycle.

## Summary

The circular dependency is in the backend security/authentication bean graph.

Confirmed cycle:

```text
securityConfig
  -> OAuth2LoginSuccessHandler
  -> refreshTokenService
  -> jwtTokenService
  -> securityConfig
```

This is not production-level wiring because the security configuration class depends on OAuth runtime handlers, while the token services used by those handlers depend on JWT infrastructure beans produced by the same `SecurityConfig` class.

Spring Boot correctly rejects this by default. The solution should remove the cycle, not enable `spring.main.allow-circular-references=true`.

## Run Evidence

Command run directly from `backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

Observed first failure:

```text
Error creating bean with name 'entityManagerFactory'
Failed to initialize dependency 'flywayInitializer'
Unable to obtain connection from database
Caused by: java.net.UnknownHostException: postgres
```

This means the normal startup currently fails before Spring reaches the security bean cycle. The configured datasource host is `postgres`, which is a Docker network hostname and does not resolve from the local Maven process.

Diagnostic command run from `backend` to bypass Flyway/schema validation only for dependency tracing:

```powershell
.\mvnw.cmd "-Dspring-boot.run.arguments=--spring.flyway.enabled=false --spring.jpa.hibernate.ddl-auto=none --spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect" spring-boot:run
```

Confirmed Spring failure:

```text
The dependencies of some of the beans in the application context form a cycle:

securityConfig
  OAuth2LoginSuccessHandler
  refreshTokenService
  jwtTokenService
```

Spring also reports:

```text
Requested bean is currently in creation: Is there an unresolvable circular reference or an asynchronous initialization dependency?
```

## Exact Location

### 1. `SecurityConfig` depends on OAuth handlers

File: `backend/src/main/java/backend/config/SecurityConfig.java`

Relevant lines:

```text
35: @AllArgsConstructor
40: private final JwtProperties jwtProperties;
41: private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
42: private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;
56: .oauth2Login(oauth2 -> oauth2
58:         .successHandler(oAuth2LoginSuccessHandler)
60:         .failureHandler(oAuth2LoginFailureHandler))
```

Because `SecurityConfig` uses `@AllArgsConstructor`, Spring must construct `SecurityConfig` with `OAuth2LoginSuccessHandler` before it can use any `@Bean` factory methods declared inside `SecurityConfig`.

### 2. `SecurityConfig` also owns the JWT infrastructure bean

File: `backend/src/main/java/backend/config/SecurityConfig.java`

Relevant lines:

```text
96: @Bean
97: public JwtEncoder jwtSigning()  {
99:     byte[] array = Base64.getDecoder().decode(jwtProperties.getAccessSecret());
104:    return NimbusJwtEncoder.withSecretKey(secret).build();
```

The `JwtEncoder` bean is created by calling a method on the `securityConfig` bean. Therefore any service that needs `JwtEncoder` indirectly needs `securityConfig` to finish creation first.

### 3. OAuth success handler depends on refresh-token service

File: `backend/src/main/java/backend/security/oauth/OAuth2LoginSuccessHandler.java`

Relevant lines:

```text
23: private final OAuthAccountService oAuthAccountService;
24: private final RefreshTokenService refreshTokenService;
25: private final AuthCookieService authCookieService;
26: private final OAuthLoginProperties oAuthLoginProperties;
27: private final OAuth2LoginFailureHandler failureHandler;
29: public OAuth2LoginSuccessHandler(
31:         RefreshTokenService refreshTokenService,
52:         RefreshTokenDto refreshToken = refreshTokenService.issueInitialRefreshToken(user.getId());
```

This part is conceptually valid: OAuth success needs to issue the same app refresh cookie as password login. The problem is not that the success handler depends on `RefreshTokenService`; the problem is where the JWT beans live and how `SecurityConfig` is constructed.

### 4. Refresh-token service depends on JWT token service

File: `backend/src/main/java/backend/service/RefreshTokenService.java`

Relevant lines:

```text
27: public RefreshTokenService(..., JwtProperties jwtProperties, JwtTokenService jwtTokenService) {
31:     this.jwtTokenService = jwtTokenService;
37: private final JwtTokenService jwtTokenService;
103: String accessToken = jwtTokenService.generateAccessTokenOnRefresh(refreshToken.getUser());
```

This is also conceptually valid because refresh rotation returns a new access token.

### 5. JWT token service depends on `JwtEncoder`

File: `backend/src/main/java/backend/service/JwtTokenService.java`

Relevant lines:

```text
18: public JwtTokenService(JwtProperties jwtProperties, JwtEncoder jwtEncoder) {
20:     this.jwtEncoder = jwtEncoder;
26: public final JwtEncoder jwtEncoder;
49: return jwtEncoder.encode(...)
75: return jwtEncoder.encode(...)
```

This dependency completes the cycle because `JwtEncoder` is produced by `SecurityConfig`, while `SecurityConfig` currently requires the OAuth success handler in its constructor.

## Root Cause

`SecurityConfig` has two responsibilities mixed into one Spring bean:

```text
1. Web security filter-chain wiring that needs OAuth success/failure handlers.
2. Low-level JWT encoder/decoder bean creation used by JwtTokenService.
```

That creates this bootstrapping conflict:

```text
To create securityConfig:
  Spring needs OAuth2LoginSuccessHandler.

To create OAuth2LoginSuccessHandler:
  Spring needs RefreshTokenService.

To create RefreshTokenService:
  Spring needs JwtTokenService.

To create JwtTokenService:
  Spring needs JwtEncoder.

To create JwtEncoder:
  Spring needs securityConfig, because jwtSigning() is a @Bean method on SecurityConfig.
```

## Production Assessment

This should not be solved with:

```properties
spring.main.allow-circular-references=true
```

That setting hides a design problem and makes bean initialization order fragile. It also makes future security changes harder to reason about.

This should also not be solved with broad `@Lazy` injection as the primary design. `@Lazy` can hide the startup cycle but keeps the same architectural coupling.

## Recommended Fix Direction

Preferred production-grade direction:

```text
Move JWT infrastructure beans out of SecurityConfig into a separate configuration class.
```

For example:

```text
JwtConfig
  -> JwtEncoder bean
  -> JwtDecoder bean
  -> depends only on JwtProperties

SecurityConfig
  -> SecurityFilterChain bean
  -> AuthenticationManager bean
  -> PasswordEncoder bean
  -> receives OAuth handlers only where the filter chain is built
```

This makes the graph acyclic:

```text
JwtConfig
  -> JwtEncoder
  -> JwtTokenService
  -> RefreshTokenService
  -> OAuth2LoginSuccessHandler
  -> SecurityFilterChain
```

Also consider replacing constructor fields for OAuth handlers in `SecurityConfig` with method-parameter injection on the `SecurityFilterChain` bean:

```text
SecurityFilterChain appSecurityFilterChain(
    HttpSecurity http,
    OAuth2LoginSuccessHandler successHandler,
    OAuth2LoginFailureHandler failureHandler
)
```

That keeps the configuration class itself lightweight and avoids making every `@Bean` method on `SecurityConfig` depend on OAuth handler creation.

## Secondary Startup Blocker

The direct backend run currently also has a datasource environment issue:

```text
UnknownHostException: postgres
```

This is separate from the circular dependency. It happens earlier during normal startup because Flyway tries to connect to the database before security beans are fully created.

The OAuth implementation notes already describe the likely cause: a process-level `SPRING_DATASOURCE_URL` pointing to Docker host `postgres` can override `backend/.env`, even when local development expects `localhost`.

Fixing the circular dependency will not automatically fix the local datasource issue. Both must be clean before `.\mvnw.cmd spring-boot:run` starts successfully from `backend`.

## Final Finding

The circular dependency happened because `SecurityConfig` constructor-injects `OAuth2LoginSuccessHandler`, while `OAuth2LoginSuccessHandler` needs `RefreshTokenService`, which needs `JwtTokenService`, which needs `JwtEncoder`, and `JwtEncoder` is declared as a `@Bean` inside the same `SecurityConfig` instance.

The immediate architectural correction is to decouple JWT bean creation from web security filter-chain configuration.

## Security Features

This checklist tracks the remaining security feature requirements at the product level.

- [ ] OAuth Google sign in
- [ ] CAPTCHA
- [x] JWT
- [x] Access tokens stored in memory
- [x] Refresh token rotation is implemented with single use validations
- [x] Token revocation mechanism is in place for both access and refresh tokens
- [ ] Password recovery and reset functionality via email is implemented
- [ ] 2FA auth as an optional user enabled feature
- [ ] Role based flow user, admin and guest_user or only user
- [x] Input validation both client and server side for auth forms

Implementation links:

- Spring Security servlet architecture: https://docs.spring.io/spring-security/reference/servlet/architecture.html
- Spring Security resource server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html

## Plan Review

The implementation order is mostly correct, but the first plan was missing two cross-cutting dependencies:

- Logout and refresh-token revocation should be treated as a prerequisite for password reset, 2FA disable, and Google sign-in sessions.
- Error responses should be standardized before adding new auth branches, otherwise every feature will invent a different failure contract.

Keep the feature order, but run these foundation tasks in parallel with Phase 1:

1. Finish `/api/auth/logout` and refresh-cookie clearing.
2. Standardize `ProblemDetail` responses for auth, validation, forbidden, and conflict failures.
3. Update OpenAPI before wiring each frontend flow.
4. Add focused tests for each feature before ticking it off.

Implementation links:

- Spring Framework `ProblemDetail` error responses: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
- Spring Security testing: https://docs.spring.io/spring-security/reference/servlet/test/index.html
- Spring Framework MockMvc: https://docs.spring.io/spring-framework/reference/testing/mockmvc.html
- OpenAPI Specification: https://spec.openapis.org/oas/latest.html

Template snapshot:

```java
// Documentation template only: shape of a generic auth error response.
@ExceptionHandler(AuthenticationException.class)
@ResponseStatus(HttpStatus.UNAUTHORIZED)
ProblemDetail authenticationFailed(AuthenticationException ex) {
    return ProblemDetail.forStatusAndDetail(
            HttpStatus.UNAUTHORIZED,
            "Authentication failed"
    );
}
```

## Current Pipeline Snapshot

Backend:

- `SecurityConfig` permits `/api/auth/login`, `/api/auth/register`, and `/api/auth/refresh`, then requires JWT authentication for every other route.
- `AuthController` exposes register, login, refresh, and the protected `/api/demo` route.
- `AuthService` owns password registration and credential login.
- `RefreshTokenService` owns initial refresh-token issuance and refresh-token rotation.
- `JwtTokenService` creates self-issued JWT access tokens with `sub`, `iat`, `exp`, and `jti`.
- `User`, `Authority`, `GuestUser`, `RefreshToken`, and `Role` already provide partial schema concepts for roles, Google authorization, guest users, and sessions.

Frontend:

- `auth/api.ts` calls login, register, refresh, and sends cookies with `credentials: "include"` where needed.
- `AuthProvider` stores the access-token session in React state only.
- `PrivateRoute` guards dashboard access using in-memory authenticated state.
- `LoginPage` and `RegisterPage` contain the current auth forms and client-side validation.

OpenAPI and docs:

- `docs/api/openapi.yaml` already documents current auth routes and planned password reset routes.
- `docs/security/SECURITY_ACCESS_SESSION_TOKENS.md` tracks the token/session plan separately.

Implementation links:

- Spring Security `authorizeHttpRequests`: https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- React context: https://react.dev/reference/react/createContext
- React `useContext`: https://react.dev/reference/react/useContext
- MDN Fetch credentials: https://developer.mozilla.org/en-US/docs/Web/API/RequestInit#credentials

Template snapshot:

```ts
// Documentation template only: preserve the current in-memory access-token model.
type AuthSession = {
  id: string;
  accessToken: string;
  tokenType: "Bearer";
  expiresIn: number;
  roles?: string[];
};

type AuthContextValue = {
  authenticatedSession: AuthSession | null;
  login: (session: AuthSession) => void;
  logout: () => void;
};
```

## Recommended Order

Implement in this order:

1. Role based flow
2. Password recovery and reset
3. CAPTCHA / anti-automation
4. Optional 2FA
5. Google sign in

Reason: roles affect JWT claims and route authorization; password reset needs stable email identity; CAPTCHA should protect the highest-risk auth entry points; 2FA depends on the final login/session flow; Google sign in should integrate into the same local-user, role, token, and optional-2FA model instead of becoming a parallel auth system.

Implementation links:

- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- OWASP ASVS project: https://owasp.org/www-project-application-security-verification-standard/

Template snapshot:

```text
Feature sequencing rule:

Role model -> token claims -> route authorization -> account recovery -> abuse controls
-> second-factor challenge -> federated identity -> full regression testing.
```

## Phase 1: Role Based Flow

Requirement:

- [ ] Role based flow user, admin and guest_user or only user

Decision to make first:

- Use `USER` and `ADMIN` as authenticated roles.
- Treat `guest_user` as a checkout/order identity, not an authenticated Spring Security role, unless the product explicitly needs guest dashboard access.

Backend plan:

- Normalize `Authority` so a user can have one or more roles.
- Decide whether the database stores roles in `authority`, on `app_user`, or through a join table.
- Assign `USER` during local registration.
- Add an admin seeding strategy that does not allow public registration as admin.
- Add roles to JWT access-token claims only after the persisted role model is stable.
- Add a Spring Security JWT authority converter so protected routes can distinguish `ROLE_USER` and `ROLE_ADMIN`.
- Split authorization rules in `SecurityConfig`, for example public catalog routes, authenticated user routes, and admin-only product management routes.

Frontend plan:

- Add role fields to auth response types only after backend returns them.
- Keep `PrivateRoute` for authenticated routes.
- Add a role-aware route guard for admin-only pages when an admin route exists.
- Update navigation visibility based on role, but never depend on frontend hiding as the security control.

Acceptance checks:

- New registered users receive `USER`.
- Admin role cannot be self-assigned through register or profile update.
- A user token cannot call an admin-only endpoint.
- An admin token can call an admin-only endpoint.
- JWT authority mapping is covered by backend tests.

Implementation links:

- Spring Security authorization: https://docs.spring.io/spring-security/reference/servlet/authorization/index.html
- `authorizeHttpRequests` examples: https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- JWT authority mapping: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- `JwtGrantedAuthoritiesConverter` API: https://docs.spring.io/spring-security/reference/7.0/api/java/org/springframework/security/oauth2/server/resource/authentication/JwtGrantedAuthoritiesConverter.html

Template snapshots:

```java
// Documentation template only: route-level role policy.
@Bean
SecurityFilterChain appSecurityFilterChain(HttpSecurity http) throws Exception {
    return http
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/products/**").hasRole("ADMIN")
                    .requestMatchers("/api/orders/**", "/api/profile/**").hasRole("USER")
                    .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt
                    .jwtAuthenticationConverter(jwtAuthenticationConverter())
            ))
            .build();
}
```

```java
// Documentation template only: map a custom "roles" claim to ROLE_* authorities.
@Bean
JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
    roles.setAuthoritiesClaimName("roles");
    roles.setAuthorityPrefix("ROLE_");

    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(roles);
    return converter;
}
```

```java
// Documentation template only: include roles when minting the access token.
JwtClaimsSet claims = JwtClaimsSet.builder()
        .subject(user.getEmail())
        .issuedAt(now)
        .expiresAt(now.plus(jwtProperties.getAccessExpiry()))
        .id(UUID.randomUUID().toString())
        .claim("roles", List.of("USER"))
        .build();
```

```ts
// Documentation template only: frontend guard remains UX, not security.
function hasRequiredRole(session: AuthSession | null, role: string): boolean {
  return Boolean(session?.roles?.includes(role));
}
```

## Phase 2: Password Recovery And Reset

Requirement:

- [ ] Password recovery and reset functionality via email is implemented

Backend plan:

- Add a `password_reset_token` persistence model with token hash, user id, creation time, expiry time, consumed time, and request metadata.
- Expose `POST /api/auth/password-reset/request`.
- Always return a generic accepted response so the API does not reveal whether an email exists.
- Generate a high-entropy one-time reset token and store only its hash.
- Send the raw reset token to the user's email through a configured mail provider.
- Expose `POST /api/auth/password-reset/confirm`.
- Validate token existence, expiry, and unused state.
- On successful reset, update the password hash, mark the reset token consumed, revoke active refresh tokens for that user, and require login again.
- Decide whether password reset also clears optional 2FA recovery state once Phase 4 exists.

Frontend plan:

- Add a forgot-password request page linked from `LoginPage`.
- Add a reset-confirm page that accepts the token from the reset link.
- Use generic success messages for both existing and non-existing email addresses.
- Do not auto-login after reset; route the user back to login.

OpenAPI/docs plan:

- Update the existing planned password reset paths in `docs/api/openapi.yaml` when the contract is final.
- Document token expiry, one-time-use behavior, and refresh-token revocation in security docs.

Acceptance checks:

- Requesting reset for any email returns the same response shape and timing class.
- Reset token is single use.
- Expired reset token is rejected.
- Password changes invalidate active refresh-token sessions.
- Reset token is never stored in raw form.

Implementation links:

- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- Spring Security password storage: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html
- Spring Boot email support: https://docs.spring.io/spring-boot/reference/io/email.html
- Spring Framework email support: https://docs.spring.io/spring-framework/reference/integration/email.html

Template snapshots:

```sql
-- Documentation template only: Flyway-style table shape.
CREATE TABLE password_reset_token (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id),
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    consumed_at TIMESTAMP,
    request_ip VARCHAR(64),
    request_user_agent VARCHAR(512)
);
```

```java
// Documentation template only: request endpoint returns generic acceptance.
@PostMapping("/auth/password-reset/request")
ResponseEntity<Void> requestPasswordReset(
        @RequestBody @Valid PasswordResetRequest request
) {
    passwordResetService.requestReset(request.email());
    return ResponseEntity.accepted().build();
}
```

```java
// Documentation template only: confirm endpoint consumes a one-time token.
@PostMapping("/auth/password-reset/confirm")
ResponseEntity<Void> confirmPasswordReset(
        @RequestBody @Valid PasswordResetConfirmRequest request
) {
    passwordResetService.resetPassword(request.token(), request.password());
    return ResponseEntity.noContent().build();
}
```

```java
// Documentation template only: service behavior, not full implementation.
void resetPassword(String rawToken, String newPassword) {
    String tokenHash = tokenHasher.hash(rawToken);
    PasswordResetToken token = repository.findUsableToken(tokenHash, Instant.now())
            .orElseThrow(() -> new BadCredentialsException("Invalid reset token"));

    User user = token.getUser();
    user.setHashedPassword(passwordEncoder.encode(newPassword));
    token.setConsumedAt(Instant.now());
    refreshTokenRepository.revokeAllActiveTokensForUser(user.getId());
}
```

```ts
// Documentation template only: frontend API contract.
export async function requestPasswordReset(email: string): Promise<void> {
  await fetch(`${baseUrl}/auth/password-reset/request`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email }),
  });
}
```

## Phase 3: CAPTCHA / Anti-Automation

Requirement:

- [ ] CAPTCHA

Decision to make first:

- Prefer adaptive CAPTCHA or anti-automation checks on risky auth events instead of showing CAPTCHA on every request.
- Protect register, login after repeated failures, password-reset request, and possibly checkout guest flows.

Backend plan:

- Choose a provider contract, for example Turnstile, hCaptcha, or reCAPTCHA.
- Add server-side verification service that sends the CAPTCHA token to the provider and validates the provider response.
- Make CAPTCHA verification required for the selected endpoints based on a clear policy.
- Add rate limiting or request throttling alongside CAPTCHA; CAPTCHA alone is not a complete abuse-control system.
- Keep provider secret keys in environment variables.
- Return generic auth errors where CAPTCHA failure could otherwise help enumeration.

Frontend plan:

- Add provider widget or challenge token collection to the protected auth forms.
- Send `captchaToken` with register, password-reset request, and login only when the backend policy requires it.
- Handle provider loading failures with a usable error state.

Acceptance checks:

- Auth endpoints reject missing or invalid CAPTCHA tokens when policy requires CAPTCHA.
- Server verifies CAPTCHA result with the provider; the frontend result is not trusted by itself.
- Repeated failed login attempts trigger the expected CAPTCHA requirement.
- Provider secrets are not bundled into frontend code.

Implementation links:

- OWASP Bot Management and Anti-Automation Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Bot_Management_and_Anti-Automation_Cheat_Sheet.html
- OWASP Automated Threats to Web Applications: https://owasp.org/www-project-automated-threats-to-web-applications/
- Cloudflare Turnstile server-side validation: https://developers.cloudflare.com/turnstile/get-started/server-side-validation/
- hCaptcha server-side verification: https://docs.hcaptcha.com/
- Google reCAPTCHA verification: https://developers.google.com/recaptcha/docs/verify
- Spring Framework REST clients: https://docs.spring.io/spring-framework/reference/integration/rest-clients.html

Template snapshots:

```java
// Documentation template only: add a challenge token to risky requests.
public record CaptchaProtectedLoginRequest(
        @NotBlank String userNameOrEmail,
        @NotBlank String password,
        String captchaToken
) {}
```

```java
// Documentation template only: provider verification boundary.
@Service
class CaptchaVerifier {
    private final RestClient restClient;
    private final CaptchaProperties properties;

    boolean verify(String captchaToken, String remoteIp) {
        if (captchaToken == null || captchaToken.isBlank()) {
            return false;
        }

        CaptchaVerifyResponse response = restClient.post()
                .uri(properties.verifyUrl())
                .body(Map.of(
                        "secret", properties.secret(),
                        "response", captchaToken,
                        "remoteip", remoteIp
                ))
                .retrieve()
                .body(CaptchaVerifyResponse.class);

        return response != null && response.success();
    }
}
```

```java
// Documentation template only: enforce CAPTCHA before account creation.
@PostMapping("/auth/register")
ResponseEntity<SignUpResponse> signup(
        @RequestBody @Valid SignUpRequest request,
        HttpServletRequest servletRequest
) {
    captchaPolicy.requireValidChallenge(request.getCaptchaToken(), servletRequest);
    SignUpResponse response = authService.register(request);
    return ResponseEntity.created(URI.create("/api/users/" + response.getId())).body(response);
}
```

```ts
// Documentation template only: send the token received from the CAPTCHA widget.
type RegisterRequest = {
  email: string;
  password: string;
  captchaToken?: string;
};
```

## Phase 4: Optional 2FA

Requirement:

- [ ] 2FA auth as an optional user enabled feature

Recommended first implementation:

- TOTP app-based 2FA as the first optional factor.
- Recovery codes generated at enrollment.
- WebAuthn can be a later stronger factor after the basic account-security flow is stable.

Backend plan:

- Add user-level 2FA settings: enabled flag, TOTP secret storage strategy, confirmation timestamp, and recovery-code hashes.
- Add enrollment endpoints: start enrollment, confirm enrollment, disable 2FA.
- Modify login so password success does not immediately issue the final normal session when 2FA is enabled.
- Issue a short-lived pending-2FA challenge state after password success.
- Add a verify-2FA endpoint that validates TOTP or recovery code, then issues the same access token and refresh cookie as normal login.
- Require current password, recent authentication, or valid 2FA before disabling 2FA.
- Add audit logging for enable, disable, failed verification, and recovery-code use.

Frontend plan:

- Add an account-security view for enabling and disabling 2FA.
- Add a post-password 2FA challenge screen in the login flow.
- Show recovery codes once during enrollment and require the user to acknowledge them.
- Preserve the existing in-memory access-token model after 2FA succeeds.

Acceptance checks:

- Users without 2FA keep the current login behavior.
- Users with 2FA receive no full session until the second factor succeeds.
- Invalid TOTP does not issue access or refresh tokens.
- Recovery codes are single use and stored hashed.
- Disabling 2FA requires a strong re-authentication step.

Implementation links:

- OWASP Multifactor Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet, reauthentication guidance: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- NIST SP 800-63B authenticator lifecycle: https://pages.nist.gov/800-63-4/sp800-63b.html
- Spring Security passkeys/WebAuthn for a later phase: https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/passkeys.html

Template snapshots:

```sql
-- Documentation template only: TOTP settings table shape.
CREATE TABLE user_mfa_settings (
    user_id UUID PRIMARY KEY REFERENCES app_user(id),
    totp_secret_ciphertext TEXT,
    enabled BOOLEAN NOT NULL DEFAULT false,
    confirmed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    disabled_at TIMESTAMP
);

CREATE TABLE user_mfa_recovery_code (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id),
    code_hash VARCHAR(255) NOT NULL,
    used_at TIMESTAMP
);
```

```java
// Documentation template only: login can return a pending second-factor state.
public sealed interface LoginResult permits LoginSuccess, MfaRequired {}

public record LoginSuccess(LoginResponse session) implements LoginResult {}

public record MfaRequired(String challengeId, long expiresInSeconds) implements LoginResult {}
```

```java
// Documentation template only: second-factor verification issues the normal session.
@PostMapping("/auth/2fa/verify")
ResponseEntity<LoginResponse> verifySecondFactor(
        @RequestBody @Valid MfaVerifyRequest request,
        HttpServletResponse response
) {
    LoginResponse session = mfaService.verifyChallengeAndIssueSession(request, response);
    return ResponseEntity.ok(session);
}
```

```java
// Documentation template only: never issue refresh cookie until TOTP succeeds.
LoginResult login(LoginRequest request) {
    User user = authenticatePassword(request);
    if (mfaService.isEnabled(user)) {
        return new MfaRequired(mfaService.createPendingChallenge(user), 300);
    }
    return new LoginSuccess(sessionIssuer.issueFullSession(user));
}
```

```ts
// Documentation template only: frontend response union for the login flow.
type LoginResult =
  | { kind: "login"; accessToken: string; tokenType: "Bearer"; expiresIn: number }
  | { kind: "mfa_required"; challengeId: string; expiresIn: number }
  | { kind: "error"; code: number; message: string };
```

## Phase 5: Google Sign In

Requirement:

- [ ] OAuth Google sign in

Architecture rule:

- Google must authenticate identity only. The application should still issue its own local access token and refresh cookie through the same session model used by password login.

Backend plan:

- Prefer Spring OAuth2 Login redirect flow for this Spring Boot backend unless there is a product reason to use Google Identity Services token handoff.
- Reuse the existing `spring-security-oauth2-client` dependency.
- Validate Google identity through OIDC, including issuer, audience, signature, expiry, and email verification.
- Link Google identity to a local `User` record by a stable provider subject, not only by email.
- Extend persistence to store provider name, provider subject, linked email, and linked timestamp.
- Decide account-linking behavior when a Google email matches an existing password account.
- After Google authentication, issue the same local JWT access token and refresh cookie used by `/api/auth/login`.
- Apply optional 2FA policy consistently: either require local 2FA after Google login for enrolled users or explicitly document why Google is trusted as enough for this app.

Frontend plan:

- Add a Google sign-in entry point to `LoginPage` and `RegisterPage`.
- On successful Google auth, consume the backend response exactly like normal login.
- Keep access token in memory through `AuthProvider`.
- Handle account-linking errors without leaking account existence unnecessarily.

Acceptance checks:

- Google ID token or OAuth callback is verified server-side.
- Unverified Google email is rejected or handled by an explicit policy.
- Google login creates or links a local user with a default `USER` role.
- Google login returns the same app session shape as password login.
- Local logout and refresh-token revocation work for Google-created sessions.

Implementation links:

- Spring Security OAuth2 Login: https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html
- Spring Security OAuth2 Login core configuration: https://docs.spring.io/spring-security/reference/7.0/servlet/oauth2/login/core.html
- Spring Boot OAuth2 client auto-configuration: https://docs.spring.io/spring-boot/reference/web/spring-security.html
- Google OpenID Connect: https://developers.google.com/identity/openid-connect/openid-connect
- Google server-side ID token verification: https://developers.google.com/identity/gsi/web/guides/verify-google-id-token
- Google Identity Services button: https://developers.google.com/identity/gsi/web/guides/display-button

Template snapshots:

```properties
# Documentation template only: Spring Boot OAuth2 client properties.
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET}
spring.security.oauth2.client.registration.google.scope=openid,email,profile
```

```java
// Documentation template only: enable OAuth2 Login and keep JWT resource server.
@Bean
SecurityFilterChain appSecurityFilterChain(HttpSecurity http) throws Exception {
    return http
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/auth/**", "/oauth2/**", "/login/oauth2/**").permitAll()
                    .anyRequest().authenticated()
            )
            .oauth2Login(oauth -> oauth
                    .successHandler(googleLoginSuccessHandler)
            )
            .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
            .build();
}
```

```java
// Documentation template only: success handler bridges Google identity to local session.
void onAuthenticationSuccess(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
) {
    OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
    OidcUser principal = (OidcUser) oauth.getPrincipal();

    if (!Boolean.TRUE.equals(principal.getEmailVerified())) {
        throw new BadCredentialsException("Google email is not verified");
    }

    User user = googleAccountService.findOrCreateLocalUser(
            "google",
            principal.getSubject(),
            principal.getEmail()
    );

    sessionIssuer.writeRefreshCookieAndRedirectWithAccessToken(user, response);
}
```

```sql
-- Documentation template only: provider identity link.
CREATE TABLE user_identity_provider (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id),
    provider_name VARCHAR(64) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    email_at_link_time VARCHAR(255),
    linked_at TIMESTAMP NOT NULL,
    UNIQUE (provider_name, provider_subject)
);
```

```tsx
// Documentation template only: redirect to the backend OAuth2 authorization endpoint.
function GoogleSignInButton() {
  return (
    <a href="http://localhost:8080/oauth2/authorization/google">
      Continue with Google
    </a>
  );
}
```

## Cross-Feature Definition Of Done

- Backend tests cover success and failure paths for each feature.
- OpenAPI documents each new or changed auth contract before frontend integration is considered complete.
- Secrets are configured through environment variables, not committed files.
- Security-sensitive tokens are stored hashed server-side where possible.
- User-facing auth errors avoid account enumeration.
- Refresh-token revocation behavior remains consistent across password login, Google login, password reset, logout, and 2FA changes.
- Frontend route guards improve UX only; backend authorization remains the real enforcement layer.

Implementation links:

- Spring Security MockMvc support: https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/index.html
- Spring Framework MockMvc: https://docs.spring.io/spring-framework/reference/testing/mockmvc.html
- Spring Boot externalized configuration: https://docs.spring.io/spring-boot/reference/features/external-config.html
- OWASP Secrets Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Secrets_Management_Cheat_Sheet.html

Template snapshot:

```java
// Documentation template only: acceptance-test shape for protected admin access.
@Test
void userTokenCannotAccessAdminRoute() throws Exception {
    mockMvc.perform(post("/api/products")
            .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
            .andExpect(status().isForbidden());
}
```

## Open Questions

### Question 1: Is a `password_reset_token` persistence model really needed?

Short answer:

- For a production-ready password reset flow, yes, a server-side persistence model is the safer default.
- The table is not extra architecture for its own sake. It exists because password reset is an authentication bypass path: whoever proves control of the reset token can take over the account password.

OWASP reason:

- OWASP recommends reset tokens that are random, long, single use, expiring, and stored securely.
- "Single use" and "expiring" are server-side rules. The backend needs durable state to know whether a token exists, whether it is expired, whether it has already been used, and which user it belongs to.

What the table gives you:

- Token lookup by hash, not by raw token.
- One-time use by setting `consumed_at`.
- Expiry by checking `expires_at`.
- Account linkage through `user_id`.
- Audit/debug metadata such as request IP and user agent.
- Ability to invalidate older reset tokens after a newer request.
- Ability to revoke active refresh-token sessions after password change.

Tradeoffs:

- More schema and service code.
- More tests are needed.
- More cleanup work, because expired/consumed reset tokens should eventually be removed.
- Better production behavior: replay protection, expiry enforcement, auditability, and safer incident response.

Simpler alternative:

- A stateless signed JWT reset token could avoid a table, but it is weaker for this project because immediate single-use invalidation is difficult without server-side state.
- If the reset token leaks, the backend cannot reliably mark only that token as consumed before expiry unless it stores some state anyway.
- For learning or a prototype, stateless reset tokens are simpler. For production-style behavior, persisted hashed reset tokens are the clearer model.

Implementation links:

- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- Spring Security password storage: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html

### Question 2: Why does CAPTCHA need a backend verifier if the widget is on the frontend?

Short answer:

- CAPTCHA has a frontend part and a backend part.
- The frontend part shows the challenge and receives a provider token.
- The backend part verifies that provider token before accepting the protected API call.

Why frontend-only is not enough:

- Attackers do not have to use the React app.
- They can call `POST /api/auth/register` directly with curl, scripts, or bots.
- If the backend trusts only that the frontend displayed CAPTCHA, the API is still unprotected.
- The backend must verify the CAPTCHA token with the provider because the backend is the authority deciding whether registration is accepted.

For this project:

- Keep it simple: require CAPTCHA only for registration first.
- Later, add it to password-reset request or login only if abuse appears.
- The first implementation does not need adaptive policy, risk scoring, or multiple endpoints.

Minimal registration flow:

1. User fills `RegisterPage`.
2. CAPTCHA widget returns a `captchaToken` to the frontend.
3. Frontend sends `email`, `password`, and `captchaToken` to `/api/auth/register`.
4. Backend sends `captchaToken` plus the secret key to the CAPTCHA provider verify endpoint.
5. Provider says success or failure.
6. Backend creates the account only when verification succeeds.

Tradeoffs:

- Backend verification adds one external API call during registration.
- Provider downtime can block registration unless you define a fail-open or fail-closed policy.
- Secret key management is required on the backend.
- The protection is real because it guards the API boundary, not only the browser UI.

Recommended simple policy:

- Registration: CAPTCHA required.
- Login: no CAPTCHA initially.
- Password reset request: no CAPTCHA initially unless abuse appears.
- Checkout guest flow: no CAPTCHA initially unless abuse appears.

Implementation links:

- OWASP Bot Management and Anti-Automation Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Bot_Management_and_Anti-Automation_Cheat_Sheet.html
- Cloudflare Turnstile server-side validation: https://developers.cloudflare.com/turnstile/get-started/server-side-validation/
- hCaptcha server-side verification: https://docs.hcaptcha.com/
- Google reCAPTCHA verification: https://developers.google.com/recaptcha/docs/verify

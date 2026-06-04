# TODO: Google OAuth Sign-In Roadmap

Branch context: `feature/security-oauth-roles/SC-3`

This branch has already started moving local password authentication away from `User.hashedPassword` into `PasswordCredential`. Google OAuth should build on that split instead of adding password-like behavior to Google users.

Official references to use while implementing:

- Spring Security OAuth2 Login: https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html
- Spring Security OAuth2 Client: https://docs.spring.io/spring-security/reference/servlet/oauth2/client/index.html
- Spring Security Resource Server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- Google OpenID Connect: https://developers.google.com/identity/openid-connect/openid-connect
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html

## 1. Stabilize Current Password-Credential Branch First

Before adding Google OAuth, make the current local login model compile and validate cleanly.

Current intended model:

```text
User = internal app account
PasswordCredential = local password login credential
Authority = application role and coarse authorization metadata
SecurityUser = Spring Security adapter for local password login
```

Tasks:

- Confirm `User` no longer stores `hashedPassword`.
- Confirm `PasswordCredential` owns `password_credential.user_id`.
- Confirm `SecurityUser.getPassword()` returns the password hash passed into the constructor.
- Confirm `JpaUserDetailsService` loads `PasswordCredential` by `user.id`.
- Update tests that still expect `User.getHashedPassword()`.
- Run backend validation after migrations are aligned.

Pseudo flow:

```text
registerLocal(request):
    if email already exists:
        reject duplicate

    authority = new Authority(role = USER, googleAuthorized = false)
    save authority

    user = new User(email = request.email, authority = authority, createdAt = now)
    save user

    credential = new PasswordCredential(user = user, hashedPassword = encode(request.password), createdAt = now)
    save credential

    return SignUpResponse(user.id, user.email)
```

```text
loginLocal(request):
    authenticationRequest = unauthenticated(request.userNameOrEmail, request.password)
    authenticationResult = authenticationManager.authenticate(authenticationRequest)

    securityUser = authenticationResult.principal
    accessToken = jwtTokenService.generateAccessTokenOnLogin(authenticationResult)
    refreshToken = refreshTokenService.issueInitialRefreshToken(securityUser.id)

    set refresh cookie
    return LoginResponse(securityUser.id, accessToken, role)
```

```text
JpaUserDetailsService.loadUserByUsername(identifier):
    user = find by email if identifier looks like email, else by username
    if user missing:
        throw UsernameNotFoundException

    credential = find PasswordCredential by user.id
    if credential missing:
        throw UsernameNotFoundException or authentication failure

    return SecurityUser(user, credential.hashedPassword)
```

## 2. Add OAuth Identity Domain

Do not use `googleAuthorized` as the source of truth. It can remain metadata, but it cannot identify the Google account.

Add a dedicated OAuth identity entity/table:

```text
oauth_identity
- id UUID primary key
- provider varchar not null
- provider_subject varchar not null
- email_at_link_time varchar
- email_verified boolean not null
- linked_at timestamp not null
- user_id UUID not null unique/many-to-one decision
```

Recommended constraints:

```text
unique(provider, provider_subject)
foreign key user_id references app_user(id)
```

Initial provider enum:

```text
OAuthProvider
- GOOGLE
```

Pseudo entity relationship:

```text
OAuthIdentity owns user_id -> app_user.id
User may have zero or more OAuthIdentity rows
```

Reason:

```text
A user may later support password + Google, or Google + another provider.
```

## 3. Decide Google Account Creation Policy

For this ecommerce-style app, use just-in-time registration unless there is a product reason to block new Google users.

Policy A: Just-in-time registration:

```text
First Google sign-in creates User + Authority + OAuthIdentity.
Later Google sign-in loads the existing OAuthIdentity and linked User.
```

Policy B: Existing account only:

```text
Google sign-in only links/logs in if an internal User already exists.
Unknown Google identities are rejected.
```

Recommended for current branch:

```text
Use Policy A first.
```

## 4. Add OAuth Account Service

Create a service dedicated to Google identity resolution. Do not put this logic in `JpaUserDetailsService` because that service belongs to password login.

Possible service name:

```text
OAuthAccountService
```

Responsibilities:

- Read provider attributes from Spring's OAuth principal.
- Validate that Google provided a stable `sub`.
- Require verified email before using email for account creation/linking.
- Find existing `OAuthIdentity` by provider and provider subject.
- Create a new internal `User` when policy allows first-time Google registration.
- Return the internal `User` to the token issuing layer.

Pseudo flow:

```text
handleGoogleAuthenticatedPrincipal(oauthPrincipal):
    googleSub = oauthPrincipal.attribute("sub")
    email = oauthPrincipal.attribute("email")
    emailVerified = oauthPrincipal.attribute("email_verified")

    if googleSub is blank:
        reject authentication

    identity = oauthIdentityRepository.findByProviderAndProviderSubject(GOOGLE, googleSub)

    if identity exists:
        return identity.user

    if emailVerified is not true:
        reject or require manual account flow

    existingUser = userRepository.findUserByEmail(email)

    if existingUser exists:
        user = existingUser
    else:
        authority = new Authority(role = USER, googleAuthorized = true)
        save authority

        user = new User(email = email, authority = authority, createdAt = now)
        save user

    identity = new OAuthIdentity(
        provider = GOOGLE,
        providerSubject = googleSub,
        emailAtLinkTime = email,
        emailVerified = emailVerified,
        linkedAt = now,
        user = user
    )
    save identity

    if user.authority.googleAuthorized is false:
        set true if keeping this metadata flag

    return user
```

Security note:

```text
Google `sub` is the stable external identity. Email is useful, but it is not the permanent account key.
```

## 5. Add OAuth Success Handling

Google OAuth login should not return directly into `DaoAuthenticationProvider`. It should use Spring OAuth2 Login and a success handler.

Security config target shape:

```text
http
    .oauth2Login(oauth -> oauth
        .successHandler(customOAuth2SuccessHandler)
        .failureHandler(customOAuth2FailureHandler)
    )
    .oauth2ResourceServer(jwt -> jwt.jwtAuthenticationConverter(...))
```

Success handler responsibilities:

```text
onAuthenticationSuccess(request, response, authentication):
    oauthPrincipal = authentication.principal
    user = oauthAccountService.handleGoogleAuthenticatedPrincipal(oauthPrincipal)

    accessToken = jwtTokenService.generateAccessTokenForUser(user)
    refreshToken = refreshTokenService.issueInitialRefreshToken(user.id)

    write refresh cookie
    redirect to frontend callback route with access token response strategy
```

Important design point:

```text
After OAuth succeeds, issue the same application JWT and refresh cookie used by password login.
```

Do not use the Google access token as the API bearer token for this app.

## 6. Token Issuing Refactor

Current `JwtTokenService` issues login tokens from `Authentication` and refresh tokens from `User`.

OAuth success naturally has a `User`, not a `SecurityUser` from password login. Add or use a common token method that accepts `User`.

Target shape:

```text
generateAccessTokenForUser(user):
    sub = user.id
    role = user.authority.role
    iat = now
    exp = now + access expiry
    jti = random UUID
    claim Role = role
    return encoded JWT
```

Then both local login and OAuth login can converge:

```text
password login -> SecurityUser -> user id/role -> JWT
Google login -> User -> user id/role -> JWT
refresh -> User -> user id/role -> JWT
```

## 7. Refresh Cookie Strategy

Keep OAuth and password login consistent.

Shared cookie rules:

```text
name = refresh
HttpOnly = true
Secure = true outside local development
SameSite = Lax or None depending frontend/backend domains
Path = /
Max-Age = refresh expiry
```

Current local development may use `Secure=false`, but production should not.

Pseudo helper:

```text
addRefreshCookie(response, refreshTokenDto):
    cookie = new Cookie("refresh", refreshTokenDto.refreshToken)
    cookie.httpOnly = true
    cookie.secure = environment is production
    cookie.path = "/"
    cookie.maxAge = refreshTokenDto.exp.seconds
    response.addCookie(cookie)
```

## 8. Backend Routes And Redirects

Spring default OAuth routes:

```text
GET /oauth2/authorization/google
GET /login/oauth2/code/google
```

Frontend login button can redirect the browser to backend OAuth authorization start:

```text
window.location.href = backendBaseUrlWithoutApi + "/oauth2/authorization/google"
```

Potential frontend callback route:

```text
/oauth/callback
```

OAuth success handler redirect options:

```text
Option A: redirect frontend with short-lived one-time code, frontend exchanges it for app session
Option B: redirect frontend with access token in URL fragment
Option C: backend sets refresh cookie and redirects frontend, then frontend calls /api/auth/refresh to obtain access token
```

Recommended for current project:

```text
Use Option C first.
```

Reason:

```text
The refresh cookie already exists as the durable browser session mechanism. Avoid putting access tokens into query strings.
```

Pseudo success redirect:

```text
backend sets refresh cookie
backend redirects to http://localhost:5173/oauth/callback
frontend callback calls /api/auth/refresh with credentials include
backend returns AuthResponse(accessToken)
frontend stores authenticatedSession
frontend navigates to /dashboard
```

## 9. Frontend Work

Current frontend auth flow:

```text
LoginPage submits password form through auth/api.ts login()
AuthProvider stores LoginResponse in React state
PrivateRoute checks authenticatedSession
```

Add Google entry without replacing local login.

Tasks:

- Add Google button/link to login page when markup work is allowed.
- Add API helper or direct redirect for OAuth start.
- Add `/oauth/callback` route.
- Callback page calls `refresh()` with credentials included.
- AuthProvider receives access token response and stores a session-like object.
- Navigate to dashboard after successful refresh.

Pseudo frontend flow:

```text
startGoogleLogin():
    window.location.href = backendOrigin + "/oauth2/authorization/google"
```

```text
OAuthCallbackPage.onMount():
    response = refresh()

    if response has accessToken:
        session = build LoginResponse-compatible object from AuthResponse
        authContext.login(session)
        navigate("/dashboard")
    else:
        navigate("/login") with error state
```

Type alignment needed:

```text
AuthResponse currently lacks id, success, and kind.
Either extend refresh response or create a separate session type that can represent refreshed/OAuth sessions.
```

## 10. Security Config Work

Current `SecurityConfig` has resource-server JWT support but no OAuth2 Login success handler wiring.

Tasks:

- Permit OAuth authorization and callback paths if needed.
- Add `oauth2Login(...)` to the filter chain.
- Keep JWT resource-server configuration for API bearer-token requests.
- Keep `hasAuthority("USER")` and `hasAuthority("ADMIN")` aligned with JWT `Role` claim conversion.
- Make OAuth success handler issue app tokens, not Google tokens.

Pseudo config shape:

```text
authorizeHttpRequests:
    permit /api/auth/login
    permit /api/auth/register
    permit /api/auth/refresh
    permit /oauth2/authorization/google
    permit /login/oauth2/code/google
    protect /api/profile/** with USER
    protect /api/admin/** with ADMIN
    any other request authenticated

oauth2Login:
    successHandler = appOAuth2SuccessHandler
    failureHandler = appOAuth2FailureHandler

oauth2ResourceServer:
    jwtAuthenticationConverter = current Role converter
```

## 11. Database Migration Work

Current branch has `V6__migration__password_credential.sql`.

OAuth needs a later migration, likely `V7`:

```text
CREATE TABLE oauth_identity
(
    id UUID NOT NULL,
    provider VARCHAR(50) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    email_at_link_time VARCHAR(255),
    email_verified BOOLEAN NOT NULL,
    linked_at TIMESTAMP NOT NULL,
    user_id UUID NOT NULL,
    CONSTRAINT pk_oauth_identity PRIMARY KEY (id)
);

ALTER TABLE oauth_identity
    ADD CONSTRAINT fk_oauth_identity_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE oauth_identity
    ADD CONSTRAINT uc_oauth_identity_provider_subject
    UNIQUE (provider, provider_subject);
```

If the relationship is designed as one user may have many providers, do not make `user_id` globally unique. If only one OAuth identity per user is intended for now, add a unique `user_id`, but that is less flexible.

Recommended:

```text
unique(provider, provider_subject)
allow many OAuthIdentity rows per User
```

## 12. Tests To Add Or Update

Current stale tests need updates because password moved out of `User`.

Password tests:

- Registration saves `User` without password hash.
- Registration saves `PasswordCredential` with encoded hash.
- Password login fails if `PasswordCredential` is missing.
- `JpaUserDetailsService` returns `SecurityUser` with credential hash.

OAuth tests:

- Existing OAuth identity logs in existing user.
- First Google login creates User + Authority + OAuthIdentity.
- Unverified email is rejected or routed to manual flow.
- Existing email can be linked only when Google email is verified.
- OAuth success handler issues refresh cookie and redirects frontend.
- Refresh after OAuth returns normal app JWT with `Role` claim.

Pseudo test:

```text
given Google principal with sub and verified email
and no existing OAuthIdentity
when OAuthAccountService handles principal
then User is created
and Authority role is USER
and OAuthIdentity provider=GOOGLE subject=sub is saved
and no PasswordCredential is created
```

## 13. Implementation Order

Recommended order for this branch:

1. Fix current password-credential tests and backend validation.
2. Confirm `V6` migration validates against entities.
3. Add `OAuthIdentity` entity, enum, repository, and `V7` migration.
4. Add `OAuthAccountService` with pure account-resolution logic.
5. Add JWT method that issues access tokens directly from `User`.
6. Add OAuth success handler that creates refresh cookie and redirects frontend.
7. Wire `oauth2Login` in `SecurityConfig`.
8. Add frontend OAuth start button/link.
9. Add frontend OAuth callback route and refresh-based session recovery.
10. Add tests for password regression and OAuth account creation/linking.
11. Run backend validation and frontend build.
12. Commit in small checkpoints.

## 14. Main Rule To Preserve

Do not let Google OAuth leak into the whole application.

Correct boundary:

```text
Only auth/account-linking code knows whether login was password or Google.
```

Every other feature should use:

```text
internal user id
role/authority
app JWT
refresh cookie
```

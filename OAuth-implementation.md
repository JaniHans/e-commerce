# Google OAuth Sign-In Implementation Plan

Branch context: `feature/security-oauth-roles/SC-3`

Goal: add Google sign-in without destabilizing password login, refresh-token rotation, JWT resource-server authorization, or the current React auth state model.

The target invariant:

```text
password login, Google login, and refresh all end with the same app session shape:
internal user id + app role + app JWT access token + HttpOnly refresh cookie
```

Google should only be an external identity provider. Product, cart, order, profile, and admin code should not know whether the user originally authenticated with password or Google.

## Official References

Use these as the implementation source of truth:

- Spring Security OAuth2 Login: https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html
- Spring Security OAuth2 Login advanced configuration: https://docs.spring.io/spring-security/reference/servlet/oauth2/login/advanced.html
- Spring Security OAuth2 Login core redirect URI configuration: https://docs.enterprise.spring.io/spring-security/reference/servlet/oauth2/login/core.html
- Spring Security Resource Server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- Spring Boot externalized configuration: https://docs.spring.io/spring-boot/reference/features/external-config.html
- Spring Boot properties and configuration: https://docs.spring.io/spring-boot/how-to/properties-and-configuration.html
- Google OpenID Connect: https://developers.google.com/identity/openid-connect/openid-connect
- OpenID Connect claim stability: https://openid.net/specs/openid-connect-core-1_0-final.html#ClaimStability
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP CSRF Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html

Key official facts:

- Spring Security's default OAuth login start link is `/oauth2/authorization/{registrationId}`. For Google, that is `/oauth2/authorization/google`.
- Spring Security's default OAuth authorization response endpoint is `/login/oauth2/code/*`. For Google, that is `/login/oauth2/code/google`.
- Google must be configured with the backend redirect URI, not the frontend callback route.
- Google says not to use email as the permanent user identifier; use the `sub` claim.
- OpenID Connect says issuer plus subject is the stable unique identity pair.
- Spring Boot already supports externalized configuration through properties files, environment variables, and command-line arguments.

## Current Project State

Backend pieces already present:

```text
User = internal account identity
PasswordCredential = local password credential
Authority = app role metadata
RefreshToken = persisted refresh session state
OAuthIdentity = external identity relation
JwtTokenService = app JWT access-token generation
RefreshTokenService = refresh-token issuing and rotation
AuthController = local password login/register/refresh/logout endpoints
SecurityConfig = CORS + JWT resource server + local AuthenticationManager
```

Frontend pieces already present:

```text
LoginPage -> calls auth/api.ts login()
auth/api.ts -> talks to /api/auth/login and /api/auth/refresh
AuthProvider -> stores authenticatedSession in memory
PrivateRoute -> requires authenticatedSession
App.tsx -> routes /login, /register, /dashboard, etc.
```

Important stability rule:

```text
Do not replace the existing password login flow.
Add Google login as another way to create the same internal session.
```

## OAuthIdentity Data Model

Current intended table:

```text
oauth_identity / oauth-identity, depending on current entity table name
- id UUID primary key
- provider varchar not null
- provider_subject varchar not null
- email_at_link_time varchar
- email_verified boolean not null
- linked_at timestamp not null
- user_id UUID not null
```

Required constraints:

```text
unique(provider, provider_subject)
foreign key user_id references app_user(id)
```

Relationship:

```text
app_user 1 -> 0..* oauth_identity
oauth_identity many -> 1 app_user
```

Do not make `user_id` unique unless the product explicitly wants only one external identity per internal account.

Reason:

```text
same app user may later link Google, GitHub, Facebook, or another provider
```

Identity key rule:

```text
provider + provider_subject = external identity key
email_at_link_time = metadata only
```

For Google:

```text
provider = google, or the issuer URI if you choose issuer-based naming
provider_subject = OIDC sub claim
```

Do not use email as the permanent OAuth link key.

## The Two Callback Concepts

This is the part that is easy to confuse.

There are two different callbacks:

```text
1. Google -> backend callback
2. backend -> frontend callback
```

They are not the same route and they do not do the same job.

### 1. Google Redirects To Backend Callback

This is the OAuth/OpenID Connect protocol callback.

Default Spring Security route:

```text
GET http://localhost:8080/login/oauth2/code/google
```

This route is handled by Spring Security's OAuth2 login filter, not by a normal controller you write first.

Google sends the browser back to this route with protocol parameters like:

```text
/login/oauth2/code/google?code=...&state=...
```

What Spring does at this backend callback:

```text
validates state
exchanges authorization code for tokens at Google
validates/loads the ID token and user info
creates an OIDC/OAuth authenticated principal
calls your success handler if authentication succeeds
calls your failure handler if authentication fails
```

This is why the Google Cloud Console Authorized redirect URI must be the backend route:

```text
http://localhost:8080/login/oauth2/code/google
```

Not this:

```text
http://localhost:5173/oauth/callback
```

The frontend callback cannot safely process the authorization code in this backend-owned flow.

### 2. Backend Redirects To Frontend Callback

This is your application handoff route after Spring Security has already handled Google authentication.

Target frontend route:

```text
GET http://localhost:5173/oauth/callback
```

What happens before this redirect:

```text
OAuth success handler resolves/creates internal app_user
OAuth success handler creates app refresh token
OAuth success handler sets HttpOnly refresh cookie
OAuth success handler redirects browser to frontend /oauth/callback
```

What the frontend callback page does:

```text
POST /api/auth/refresh with credentials: include
receive app access token and role
store normal authenticatedSession in AuthProvider
navigate to /dashboard
```

Why this design is stable:

```text
OAuth success never puts app access token in URL
Google access token is never used as app bearer token
frontend receives the same app session shape as password login/refresh
```

## Full Browser Flow

The complete Google sign-in flow should look like this:

```text
1. User clicks "Continue with Google" on LoginPage.

2. Frontend navigates browser to backend:
   GET http://localhost:8080/oauth2/authorization/google

3. Spring Security creates an OAuth authorization request and redirects to Google.

4. User authenticates/consents at Google.

5. Google redirects browser to backend protocol callback:
   GET http://localhost:8080/login/oauth2/code/google?code=...&state=...

6. Spring Security exchanges code with Google and validates OIDC identity.

7. Custom OAuth success handler receives OidcUser/OAuth2User.

8. OAuthAccountService resolves internal user:
   - existing provider + subject -> load linked user
   - new verified Google email with no local account -> create User + Authority + OAuthIdentity
   - new Google subject but email already exists locally -> fail or redirect to linking-required page

9. Backend issues app refresh token for internal user.

10. Backend sets refresh cookie:
    HttpOnly, Path=/, Max-Age=refresh expiry, Secure depending on environment, SameSite policy documented.

11. Backend redirects browser to:
    http://localhost:5173/oauth/callback

12. React OAuth callback page calls:
    POST http://localhost:8080/api/auth/refresh
    credentials: include

13. Backend rotates refresh token and returns app AuthResponse.

14. React stores app session in AuthProvider and navigates to /dashboard.
```

## Backend Work Breakdown

### 1. Keep Password Login Stable

Do not remove:

```text
POST /api/auth/login
POST /api/auth/register
POST /api/auth/refresh
POST /api/auth/logout
Jwt resource-server validation
Private API authorization by app JWT Role claim
```

The password flow should continue to work while Google login is added.

### 2. Normalize App Token Generation

Current `JwtTokenService` has separate methods for login and refresh.

Target shape:

```text
generateAccessTokenForUser(User user)
```

Then both flows use it:

```text
password login -> authenticated SecurityUser -> internal User -> generateAccessTokenForUser
refresh -> refreshToken.user -> generateAccessTokenForUser
Google login -> resolved internal User -> generateAccessTokenForUser later through refresh endpoint
```

Why:

```text
all app JWTs should have the same subject, role claim, expiry, and jti logic
```

### 3. Centralize Refresh Cookie Creation

Current cookie creation exists in `AuthController.login(...)` and `AuthController.refresh(...)`.

Create one helper/service later:

```text
RefreshCookieService or AuthCookieFactory
```

Responsibilities:

```text
create refresh cookie
clear refresh cookie
choose Secure based on environment
choose SameSite policy
set Path=/
set Max-Age correctly
```

OAuth success handler should use the same cookie helper.

### 4. Add OAuthIdentity Repository

Needed lookup:

```text
findByProviderAndProviderSubject(provider, providerSubject)
```

Possibly useful later:

```text
existsByProviderAndProviderSubject(...)
findAllByUserId(...)
```

### 5. Add OAuthAccountService

This service owns account resolution and account creation.

Responsibilities:

```text
read OIDC claims
validate non-blank sub
read email and email_verified
find existing OAuthIdentity by provider + subject
create User + Authority + OAuthIdentity when allowed
reject unsafe auto-linking by email alone
return internal User
```

Do not put this logic into:

```text
JpaUserDetailsService
Product services
Cart services
Frontend-only code
```

### 6. Add OAuth Success Handler

This handler runs after Spring Security has authenticated the Google user.

Responsibilities:

```text
read Authentication principal as OidcUser/OAuth2User
call OAuthAccountService
issue initial refresh token for internal User
set refresh cookie
redirect to frontend callback URL
```

It should not return JSON because the browser is in a redirect flow, not a fetch flow.

### 7. Add OAuth Failure Handler

Failure handler should redirect to a frontend error route or login route.

Example target:

```text
http://localhost:5173/login?oauth=failed
```

Do not include sensitive error details in the URL.

### 8. Wire SecurityConfig

Keep current JWT resource-server behavior and add OAuth login.

Conceptual target:

```text
authorizeHttpRequests:
    permit /api/auth/login, /api/auth/register, /api/auth/refresh
    permit /oauth2/**
    permit /login/oauth2/**
    protect private APIs with app JWT

oauth2Login:
    successHandler(customOAuthSuccessHandler)
    failureHandler(customOAuthFailureHandler)

oauth2ResourceServer.jwt:
    existing app JWT validation
```

Important:

```text
OAuth login is browser redirect authentication.
Resource server JWT is API bearer-token authentication.
They can live in the same SecurityFilterChain, but they solve different jobs.
```

## Frontend Work Breakdown

### 1. Add Backend Origin Config

Current frontend `VITE_API_URL` includes `/api`:

```text
http://localhost:8080/api
```

Google login start needs the backend origin without `/api`:

```text
http://localhost:8080
```

Add one of these later:

```text
VITE_BACKEND_ORIGIN=http://localhost:8080
```

or safely derive it from `VITE_API_URL` if it always ends with `/api`.

Do not start OAuth with `fetch`. Use browser navigation:

```text
window.location.assign(`${backendOrigin}/oauth2/authorization/google`)
```

Reason:

```text
OAuth login is a browser redirect flow across domains, not an AJAX JSON request
```

### 2. Add Google Button To LoginPage

The button should redirect the whole browser to the backend OAuth start endpoint.

Conceptual action:

```text
Continue with Google -> window.location.assign(backendOrigin + "/oauth2/authorization/google")
```

Do not call `/api/auth/login` for Google.

### 3. Add `/oauth/callback` Frontend Route

Add route:

```text
<Route path="/oauth/callback" element={<OAuthCallbackPage/>} />
```

Page behavior:

```text
on mount:
    call refresh() with credentials: include
    if success:
        normalize response to authenticatedSession
        context.login(session)
        navigate('/dashboard')
    if failure:
        navigate('/login') or show generic auth failure
```

### 4. Normalize Auth Types

Current `LoginResponse` and `AuthResponse` are close but not identical.

Target frontend session type:

```text
AuthenticatedSession
- id or subject, if backend returns it
- accessToken
- tokenType
- expiresIn
- role/authority
- kind/session source if needed for UI only
```

The frontend should not care whether the session came from password or Google.

### 5. Keep PrivateRoute Stable

`PrivateRoute` can keep checking `authenticatedSession` for now.

Later improvement:

```text
while OAuthCallbackPage is refreshing, show loading state instead of immediately redirecting
```

This avoids redirect flicker during callback recovery.

## Environment And Secrets

You do not need another `JwtProperties.java` for Google client ID and secret.

Reason:

```text
JwtProperties is only for your app JWT settings under app.jwt.*
Google OAuth client settings are already standard Spring Security properties under spring.security.oauth2.client.registration.google.*
```

Current `application.properties` already has the correct shape:

```properties
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET}
```

Spring Boot will resolve these placeholders from externalized configuration sources such as:

```text
OS environment variables
command-line arguments
imported local .env/properties files
Docker Compose environment values
production secret managers
```

### Development Mode

Current backend config imports:

```properties
spring.config.import=optional:file:.env[.properties]
```

That means a local untracked `backend/.env` can contain:

```properties
GOOGLE_CLIENT_ID=local-dev-google-client-id
GOOGLE_CLIENT_SECRET=local-dev-google-client-secret
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/i-love-shopping
POSTGRES_USER=...
POSTGRES_PASSWORD=...
JWT_ACCESS_SECRET=...
JWT_ACCESS_EXPIRY=...
JWT_REFRESH_EXPIRY=...
```

Because `.env` is ignored by git, the real secret values should not go to GitHub/Gitea.

Use `.env.example` only for safe placeholders:

```properties
GOOGLE_CLIENT_ID=your-google-client-id
GOOGLE_CLIENT_SECRET=your-google-client-secret
```

### Important Precedence Pitfall

Spring Boot property sources have precedence. Real OS environment variables can override values from imported files.

This already showed up during migration validation:

```text
process env SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/...
backend/.env SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/...
```

The process environment won, so local Maven tried to resolve host `postgres` and failed outside Docker.

Practical rule:

```text
When running backend from local shell, ensure the shell environment does not override backend/.env with Docker-only values.
```

### Production With Docker

In production, do not bake secrets into the image and do not commit them.

Use environment injection at container runtime:

```text
GOOGLE_CLIENT_ID=production-client-id
GOOGLE_CLIENT_SECRET=production-client-secret
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/production-db
POSTGRES_USER=production-user
POSTGRES_PASSWORD=production-password
JWT_ACCESS_SECRET=production-secret
```

The same `application.properties` works in both dev and production because it only contains placeholders.

Difference:

```text
dev: values come from ignored backend/.env or local shell env
prod: values come from Docker/hosting environment/secrets
```

No new Java config class is required unless you want type-safe custom app-specific properties such as:

```text
app.frontend-url
app.cookie.secure
app.cookie.same-site
```

For Google client ID/secret, Spring Security already owns the property structure.

## Google Cloud Console Setup

For local development, configure an OAuth Client for the backend callback.

Authorized redirect URI:

```text
http://localhost:8080/login/oauth2/code/google
```

Authorized JavaScript origins may include the frontend and backend origins if Google UI/settings require them:

```text
http://localhost:5173
http://localhost:8080
```

Production will need production URLs, for example:

```text
https://api.example.com/login/oauth2/code/google
https://www.example.com
```

The redirect URI in Google Cloud must exactly match the URI Spring sends to Google.

Default Spring template:

```text
{baseUrl}/login/oauth2/code/{registrationId}
```

For registration id `google` and local backend `localhost:8080`:

```text
http://localhost:8080/login/oauth2/code/google
```

If you later run behind a reverse proxy, configure forwarded headers/proxy handling so Spring computes the external `https://...` base URL correctly.

## Implementation Order

1. Keep password auth green.
2. Confirm `OAuthIdentity` entity and migration validate.
3. Add `OAuthIdentityRepository`.
4. Add `generateAccessTokenForUser(User)` to `JwtTokenService` and make password/refresh use the shared path.
5. Add a refresh-cookie helper to remove duplication from `AuthController`.
6. Add `OAuthAccountService` with conservative linking rules.
7. Add OAuth success and failure handlers.
8. Wire `oauth2Login` into `SecurityConfig` while preserving JWT resource server validation.
9. Add frontend `VITE_BACKEND_ORIGIN` or safe backend-origin derivation.
10. Add Google button to `LoginPage`.
11. Add `OAuthCallbackPage` and `/oauth/callback` route.
12. Normalize frontend auth session typing so login and refresh results store the same shape.
13. Add backend tests for OAuth account resolution.
14. Add frontend tests or manual test script for callback refresh behavior.
15. Re-run backend validation and frontend build.

## Test Checklist

Backend tests:

- Existing password registration still creates `User + Authority + PasswordCredential`.
- Existing password login still returns app access token and refresh cookie.
- Existing refresh still rotates refresh token and returns app access token.
- Existing logout still revokes refresh token and clears cookie.
- Existing OAuth identity logs in linked internal user.
- New verified Google subject creates `User + Authority + OAuthIdentity`.
- New Google subject with existing local email does not auto-link.
- Missing `sub` fails.
- Unverified email does not create a new account.
- OAuth success handler sets refresh cookie and redirects to frontend callback.

Frontend/manual tests:

- Google button starts browser redirect, not fetch.
- Browser reaches Google and returns to backend `/login/oauth2/code/google`.
- Backend redirects to frontend `/oauth/callback`.
- Callback page calls `/api/auth/refresh` with credentials included.
- AuthProvider stores session and dashboard opens.
- No Google token or app access token appears in URL.

## Current Watch Items

- The current entity uses `@Table(name = "oauth-identity")`; architecturally `oauth_identity` is cleaner, but migration currently matches the entity.
- `AuthResponse` from refresh does not currently include user id or role in the TypeScript type. Decide whether frontend needs those after OAuth callback.
- `PrivateRoute` currently navigates during render; later this should be changed to a declarative redirect pattern to avoid render-side effects.
- Current cookies use `Secure=false`; production must set secure cookies over HTTPS.
- CSRF/origin protection must be decided before production because refresh/logout are cookie-backed endpoints.
- OAuth start and callback routes must be allowed through security config.
- Production proxy/forwarded-header handling must be correct or Google redirect URI computation can break.

## Main Rule

```text
Google authenticates the external user.
Your backend resolves that external identity to an internal app_user.
Your backend issues your own app refresh cookie and app JWT.
React stores only the app session.
Everything else in the shop uses internal user id and app role.
```

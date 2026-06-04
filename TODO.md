# TODO: Google OAuth Sign-In Roadmap

Branch context: `feature/security-oauth-roles/SC-3`

Goal: add Google sign-in without spreading Google-specific logic through the app. Password login, Google login, and refresh should all end with the same internal session shape: internal user id, role, app JWT, and refresh cookie.

Official references to use while implementing:

- Spring Security OAuth2 Login: https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html
- Spring Security OAuth2 Client: https://docs.spring.io/spring-security/reference/servlet/oauth2/client/index.html
- Spring Security Resource Server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- Google OpenID Connect: https://developers.google.com/identity/openid-connect/openid-connect
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP CSRF Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html

## Principles

- Keep `User` as the internal app account.
- Keep `PasswordCredential` as the local-password credential only.
- Add `OAuthIdentity` as the external-login credential.
- Treat Google `sub` as the external account key.
- Do not treat email as the permanent identity key.
- Do not use the Google access token as the app API bearer token.
- Do not let product, cart, order, profile, or admin code know whether login was password or Google.

## 1. Stabilize Password Login First

Current intended model:

```text
User = internal account
PasswordCredential = local password credential
Authority = application role metadata
SecurityUser = Spring Security adapter for local password login
```

Check before adding OAuth:

- `User` no longer depends on `hashedPassword`.
- `PasswordCredential` owns the password hash and `user_id` relation.
- `SecurityUser.getPassword()` returns the credential hash.
- `JpaUserDetailsService` loads `PasswordCredential` by internal user id.
- Tests no longer expect `User.getHashedPassword()`.
- Flyway migrations match the current entities.

Migration note:

```text
V1 still created app_user.hashed_password.
If existing data matters, backfill password_credential before dropping the old column.
If this is disposable dev data, still keep the final schema honest.
```

## 2. Add OAuth Identity

Add a dedicated table for external identities:

```text
oauth_identity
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

Recommended relationship:

```text
User may have many OAuthIdentity rows.
OAuthIdentity belongs to one User.
```

Do not make `user_id` unique unless the product explicitly wants only one external identity per user.

## 3. Keep Account Linking Conservative

Simple initial policy:

```text
If Google subject already exists:
    log in the linked internal user

If Google subject is new and email is verified and no internal user has that email:
    create User + Authority + OAuthIdentity

If Google subject is new and the email already belongs to a local account:
    do not auto-link
    require an explicit future account-linking flow
```

Reason:

```text
Google sub is stable.
Email can change and should not silently attach a new external login to an existing local account.
```

This is slightly less convenient, but safer and simpler than automatic email-based linking.

## 4. Add OAuth Account Service

Create one service for OAuth account resolution, for example:

```text
OAuthAccountService
```

Responsibilities:

- Read Google attributes from Spring's OAuth/OIDC principal.
- Require a non-blank `sub`.
- Require verified email only when creating a new internal account.
- Find `OAuthIdentity` by provider and subject.
- Create new `User + Authority + OAuthIdentity` only when allowed by policy.
- Return the internal `User` to token/session code.

Keep this out of `JpaUserDetailsService`; that service is for password authentication.

## 5. Centralize Token And Cookie Session Work

Before wiring OAuth success, remove duplicated session mechanics.

Target token shape:

```text
generateAccessTokenForUser(user):
    subject = user.id
    role = user.authority.role
    issuedAt = now
    expiresAt = now + access expiry
    jti = random UUID
    claim Role = role
```

Use this same app JWT path for:

```text
password login
Google login
refresh token rotation
```

Centralize refresh cookie writing:

```text
name = refresh
HttpOnly = true
Secure = true outside local development
SameSite = Lax when same-site works, None only when cross-site deployment requires it
Path = /
Max-Age = refresh expiry
```

Security note:

```text
If the browser sends refresh cookies automatically, protect cookie-backed state-changing endpoints.
At minimum, decide and document CSRF/origin protection for refresh and logout before production.
```

## 6. OAuth Success Flow

Use Spring OAuth2 Login for the browser redirect flow.

Backend routes to expect:

```text
GET /oauth2/authorization/google
GET /login/oauth2/code/google
```

Success handler behavior:

```text
onAuthenticationSuccess:
    resolve internal User through OAuthAccountService
    issue refresh token for internal user
    set refresh cookie with shared cookie helper
    redirect to frontend /oauth/callback
```

Preferred frontend recovery flow:

```text
backend redirects to frontend /oauth/callback
frontend calls POST /api/auth/refresh with credentials included
backend rotates refresh token and returns app access token
frontend stores authenticated session
frontend navigates to /dashboard
```

Avoid:

```text
access token in query string
Google access token as app bearer token
auto-linking an existing local account by matching email alone
```

## 7. Security Configuration

Keep both mechanisms in the same filter chain if practical:

```text
oauth2Login = browser Google sign-in
resourceServer.jwt = app API bearer-token validation
DaoAuthenticationProvider = local password login endpoint
```

Security config should preserve:

- Public local auth endpoints: login, register, refresh.
- OAuth start and callback routes.
- JWT resource-server validation for API requests.
- `Role` claim conversion to `USER` and `ADMIN` authorities.
- No Google token accepted as an app API token.

## 8. Frontend Work

Current frontend model:

```text
LoginPage -> auth/api.ts login()
AuthProvider stores login response
PrivateRoute checks authenticatedSession
```

Simplify before adding callback complexity:

- Create one frontend session type that can represent login and refresh results.
- Let login and OAuth callback both store that same session shape.
- Add Google start action that redirects to backend `/oauth2/authorization/google`.
- Add `/oauth/callback` route.
- In the callback page, call `refresh()` with `credentials: include`.
- On success, store session and navigate to `/dashboard`.
- On failure, navigate to `/login` with a generic authentication failure message.

## 9. Tests

Password regression tests:

- Registration creates `User` without password hash.
- Registration creates `PasswordCredential` with encoded hash.
- Password login fails when `PasswordCredential` is missing.
- `JpaUserDetailsService` returns `SecurityUser` with the credential hash.

OAuth tests:

- Existing OAuth identity logs in the linked user.
- First verified Google login creates `User + Authority + OAuthIdentity`.
- First Google login does not create `PasswordCredential`.
- Missing `sub` fails authentication.
- Unverified email does not create an account.
- Existing local email is not auto-linked by Google login.
- OAuth success handler sets refresh cookie and redirects to frontend callback.
- Refresh after OAuth returns a normal app JWT with the `Role` claim.

## Suggested Order

1. Make password login and migrations clean.
2. Add shared app-token method and shared refresh-cookie helper.
3. Decide CSRF/origin protection for cookie-backed refresh/logout.
4. Add `OAuthIdentity` entity, enum, repository, and migration.
5. Add `OAuthAccountService` with conservative linking policy.
6. Add OAuth success/failure handlers.
7. Wire `oauth2Login` while keeping JWT resource-server behavior.
8. Normalize frontend auth session typing.
9. Add Google login start and `/oauth/callback` route.
10. Add focused tests.
11. Run backend validation and frontend build.

## Main Rule

```text
Only auth and account-linking code knows whether the user logged in with password or Google.
Everything else uses internal user id, role, app JWT, and refresh cookie.
```

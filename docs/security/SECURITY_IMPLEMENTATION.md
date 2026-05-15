# JWT Access + Refresh Token Backend Plan

## Goal

Have a backend that supports:

1. registration
2. login with short-lived JWT access tokens
3. refresh with rotated refresh tokens
4. logout / revocation
5. protected endpoints authenticated by bearer access tokens

This plan is based on the current repository state, not a generic Spring Security template.

## Current State Assessment

Before implementing JWT auth properly, note the present blockers:

- The backend does not currently compile because `AuthService` stops at an unfinished `JwtEncoder` assignment.
- `SecurityConfig` permits `/api/auth/login` and `/api/auth/signup`, but it does not yet configure bearer-token authentication for protected endpoints.
- `application.properties` mixes a placeholder external `issuer-uri` with custom `app.jwt.*` secrets. That is two different models and you need to choose one.
- A `RefreshToken` entity exists, but the current model is `User -> one refresh token`, which is too limited for real sessions and device support.
- The SQL migration shown in `db/migration/V1__setup.sql` does not create a `refresh_token` table yet.
- The controller currently exposes only `login` and `signup`; there is no `refresh`, `logout`, or `me/session` endpoint yet.
- The application has moved toward Flyway-managed schema startup; keep Hibernate schema generation disabled so Flyway remains the schema source of truth.

## Recommendation Before You Start

Do **not** try to combine:

- custom username/password login
- self-issued JWT access tokens
- DB-backed refresh tokens
- Google OAuth login
- Spring Authorization Server

in one pass.

For this phase, keep the scope narrow:

1. custom registration
2. custom login
3. self-issued access JWT
4. DB-backed refresh token rotation
5. protected API with bearer access token

Google OAuth and a full authorization server can come later.

## Progress Checklist

### Flyway and schema baseline

- [x] Keep `backend/src/main/resources/db/migration` as the only Flyway source of truth
- [x] Remove or stop using `backend/migration/V1__.sql`
- [x] Make sure the kept migration includes the `refresh_token` table
- [x] Make sure `refresh_token.user_id` has a foreign key to `app_user(id)`
- [x] Stop using `spring.jpa.hibernate.ddl-auto=create-drop`
- [x] Switch startup to Flyway-managed schema creation
- [x] Run the application and confirm `flyway_schema_history` is created

### Step 1: Auth contract

- [x] Decide final auth endpoint names
- [x] Document request/response shapes in `docs/architecture/API-docs.md`
- [x] Decide whether refresh token lives only in an `HttpOnly` cookie
- [x] Decide the HTTP status codes for login, refresh, logout, and auth failures

### Step 2: Compilable auth baseline

- [x] Fix unfinished JWT logic in `AuthService`
- [x] Remove stale placeholder code and imports
- [x] Align auth response DTOs with the real contract
- [x] Get the backend compiling cleanly again

### Step 3: Access-token validation model

- [x] Commit to self-issued JWTs for this phase
- [x] Align `SecurityConfig`, JWT beans, and `app.jwt.*` properties
- [x] Remove or replace the fake external `issuer-uri` setup

### Step 4: Refresh-token persistence

- [x] Finalize the one-user-to-many-refresh-tokens model
- [x] Decide refresh-token columns needed for expiry, revocation, and rotation
- [x] Move schema ownership fully to Flyway for auth tables

### Step 5: Registration rules

- [x] Decide whether login is by email, username, or both
- [x] Decide whether `username` is mandatory at registration
- [x] Decide whether `email` is mandatory at registration
- [ ] Add or verify DB uniqueness rules for the chosen identity fields
- [x] Decide whether registration returns tokens immediately or only a success response

### Step 6: Login flow

- [x] Authenticate credentials via `AuthenticationManager`
- [x] Build the access-token claim set
- [x] Mint a short-lived access JWT
- [x] Create a refresh-token record
- [x] Set refresh token as an `HttpOnly` cookie
- [x] Return the access token in the response body

### Step 7: Protected endpoints

- [ ] Configure bearer-token processing in `SecurityFilterChain`
- [x] Configure JWT decode/verify for protected endpoints
- [ ] Map claims to authorities if roles are used
- [ ] Verify one protected endpoint without token returns `401`
- [ ] Verify one protected endpoint with valid token returns `200`
- [ ] Verify expired token returns `401`

### Step 8: Refresh flow

- [x] Implement `/api/auth/refresh`
- [x] Read refresh token from cookie
- [x] Reject missing, expired, revoked, or reused refresh tokens
- [x] Rotate refresh token on successful refresh
- [x] Issue a new access token on successful refresh

### Step 9: Logout and revocation

- [ ] Implement `/api/auth/logout`
- [ ] Revoke refresh token server-side
- [ ] Clear the refresh-token cookie
- [ ] Decide whether access-token invalidation remains expiry-based only

### Step 10: Error handling

- [ ] Standardize validation error responses
- [ ] Standardize invalid-credentials responses
- [ ] Standardize duplicate-account responses
- [ ] Standardize unauthorized / invalid / revoked token responses
- [ ] Make authentication error messages generic enough to avoid user enumeration

### Step 11: Tests

- [ ] Add registration success test
- [ ] Add registration duplicate-user test
- [ ] Add login success test
- [ ] Add login invalid-credentials test
- [ ] Add protected-endpoint without-token test
- [ ] Add protected-endpoint with-token test
- [ ] Add refresh success test
- [ ] Add refresh expired-token test
- [ ] Add refresh revoked-token test
- [ ] Add logout revocation test
- [ ] Add refresh-token reuse test

### Step 12: Hardening

- [ ] Move secrets fully to environment or secret management
- [ ] Set correct refresh-cookie flags per environment
- [ ] Document local-dev versus production cookie behavior
- [ ] Lower Spring Security logging from `TRACE`
- [ ] Confirm HTTPS assumptions for non-local environments
- [ ] Document token TTLs and rotation rules

## Step-by-Step Execution Order

### Step 1: Lock the auth contract before editing code

Define the exact backend contract first.

Decide and document:

- endpoint names:
  - `POST /api/auth/register` or keep `signup`
  - `POST /api/auth/login`
  - `POST /api/auth/refresh`
  - `POST /api/auth/logout`
  - optional `GET /api/auth/me`
- what login returns in JSON
- whether refresh token is returned in the body or only as an `HttpOnly` cookie
- which HTTP status codes are used for:
  - invalid credentials
  - duplicate registration
  - expired access token
  - invalid refresh token
  - logged-out / revoked session

Target design:

- access token: returned in response body
- refresh token: set as `HttpOnly` cookie
- protected APIs: use `Authorization: Bearer <access_token>`

Hint: update `docs/architecture/API-docs.md` first so implementation follows an agreed contract.

Official reading:

- Spring Security resource server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- OWASP Authentication Cheat Sheet, authentication responses: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html

### Step 2: Get the backend into a compilable auth baseline

Before adding features, remove the current broken/incomplete state.

You need to fix:

- unfinished JWT generation logic in `AuthService`
- any now-unused imports / placeholder beans
- response DTOs so they reflect the real contract

Acceptance check:

- `mvn test` should compile cleanly before you continue

Why this is first:

- right now, you cannot safely iterate on auth because the module is already broken at compile time

### Step 3: Choose one Spring Security model for access-token validation

You need a clear architecture decision here:

1. use Spring Security resource server support with a `JwtDecoder` for your self-issued JWTs
2. do **not** pretend you have an external issuer if you are minting tokens yourself inside this backend

Given the repo state, the correct question is:

- Are you validating JWTs produced by an external IdP?
- Or are you issuing and validating your own JWTs locally?

For this project phase, it should be the second one.

That means you need to align:

- `SecurityConfig`
- JWT encoder/decoder beans
- `app.jwt.*` properties
- removal or replacement of the fake `issuer-uri` placeholder

Official reading:

- Spring Security custom JWT / resource server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- RFC 7519 registered claims (`iss`, `sub`, `exp`, `iat`, `jti`): https://datatracker.ietf.org/doc/html/rfc7519#section-4.1

### Step 4: Normalize the persistence model for refresh tokens

The current `User` <-> `RefreshToken` one-to-one model is not the right long-term shape.

For production-style auth, you should decide whether one user can have:

- one active session only, or
- multiple sessions/devices

The better default is:

- one user to many refresh tokens

Why:

- laptop + phone + another browser session are normal
- token rotation is easier to model
- logout-per-device and logout-all-sessions become possible

Your refresh-token persistence model should support at least:

- token identifier
- user reference
- token hash or opaque token value strategy
- created timestamp
- expiry timestamp
- revoked timestamp / revoked flag
- replaced-by relation or family tracking for rotation
- optional metadata like user agent / IP

Also fix schema ownership:

- stop relying on `create-drop`
- move auth schema changes into Flyway migrations
- make sure the `refresh_token` table actually exists in migration scripts

Official reading:

- Spring Boot database initialization / Flyway guidance: https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html
- OWASP Session Management Cheat Sheet, cookies and session lifecycle: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html

### Step 5: Clean up the user model and registration rules

Current decision:

- registration uses one flexible identifier field: `userNameOrEmail`
- the identifier may be a username or an email
- `username` is not mandatory at initial registration
- `email` is not mandatory at initial registration
- registration returns a success response only, not tokens
- login accepts either username or email
- checkout, order receipts, password recovery, and security notifications require email later
- email should be verified before checkout and password recovery are treated as production-ready

This is a quick-registration model, not a full customer-profile completion model.

The remaining Step 5 work is:

- add or verify DB uniqueness rules for the chosen identifier columns
- decide the exact validation constraints for username/email/password
- document how a username-only account adds and verifies an email later
- document password-recovery behavior for username-only accounts

Also review error behavior:

- do not leak whether email or username already exists unless that is a conscious product choice

Official reading:

- Spring Security password storage: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html

### Step 6: Implement login as an authentication + token-issuance flow

Only after Steps 1-5 are stable should login issue tokens.

The login flow should be:

1. accept credentials
2. authenticate using `AuthenticationManager`
3. build JWT claims for the access token
4. mint short-lived access token
5. create refresh token record
6. set refresh token as `HttpOnly` cookie
7. return access token response body

Your access token should carry a minimal, deliberate claim set:

- `sub`
- `iat`
- `exp`
- `jti`
- optionally `iss`
- only the roles/authorities you actually use

Do not overload the token with mutable profile data.

Official reading:

- Spring Security bearer/JWT validation flow: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- RFC 7519 claims: https://datatracker.ietf.org/doc/html/rfc7519#section-4.1

### Step 7: Wire protected endpoints to actually authenticate bearer access tokens

At this stage, login may issue a token, but protected endpoints still need to trust it correctly.

You need to configure:

- bearer token processing in `SecurityFilterChain`
- JWT decoding / verification
- claim-to-authority mapping if you use roles
- authentication entrypoint / 401 behavior

Then verify with one protected endpoint, for example your existing `/api/demo`.

Acceptance check:

1. request without bearer token -> `401`
2. request with valid access token -> `200`
3. request with expired token -> `401`

### Step 8: Implement refresh-token rotation properly

This is the step many teams rush. Do not.

The refresh endpoint should:

1. read refresh token from cookie
2. look up the stored refresh-token record
3. reject missing / expired / revoked / reused token
4. issue a new access token
5. rotate refresh token
6. revoke or supersede the previous refresh token
7. set the new refresh cookie

Production-oriented answer:

- prefer storing a hash, not the raw refresh token

Also decide how you handle refresh-token reuse detection. That is a strong signal of theft or replay.

- using isRevoked boolean. If both isExpired and isRevoked are true and some one is using it again, that is signaling a theft or replay. Not sure what we should do then, log out all accounts ?

Official reading:

- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html

### Step 9: Implement logout and revocation semantics

Logout is not just "delete something in the frontend".

Your backend logout flow should:

1. identify the session refresh token
2. revoke it server-side
3. clear the cookie
4. return a stable success response

Then decide access-token behavior:

1. simplest model: access token remains valid until short expiry
2. stricter model: add access-token denylist / token-version strategy

Given the current project stage, the pragmatic choice is:

- short-lived access token
- server-side refresh-token revocation

Only add access-token denylisting if the product requirement truly needs immediate access-token invalidation.

### Step 10: Standardize exception handling and response semantics

Right now the controller returns `BAD_REQUEST` on auth failure. That is too coarse.

You need a consistent rule set for:

- validation errors
- invalid credentials
- duplicate account
- unauthorized bearer token
- invalid refresh token
- revoked refresh token

Also make responses generic enough to avoid user enumeration.

Official reading:

- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html

### Step 11: Add focused tests before you call the feature done

Do not treat auth as "works in Postman once".

You want tests for:

- registration success
- registration duplicate user/email
- login success
- login invalid credentials
- protected endpoint without token
- protected endpoint with valid token
- refresh success
- refresh with expired token
- refresh with revoked token
- logout revokes refresh token
- refresh-token reuse after rotation is rejected

Use `MockMvc` + Spring Security test support for controller/security integration tests.

Official reading:

- Spring Framework MockMvc: https://docs.spring.io/spring-framework/reference/testing/mockmvc.html
- Spring Security MockMvc setup: https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/setup.html

### Step 12: Finish the operational hardening pass

Before calling the backend "fully working", finish the non-functional auth work:

- move secrets fully to environment / secret management
- ensure refresh cookie uses the right flags per environment
- document local-dev cookie behavior separately from production
- lower noisy security logging from `TRACE`
- confirm HTTPS assumptions for non-local environments
- document token TTLs and rotation rules

Official reading:

- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html

## Suggested Milestones

Use these as stop points instead of trying to finish everything in one pass.

### Milestone A

- backend compiles
- registration works
- login returns a valid access token
- one protected endpoint accepts the access token

### Milestone B

- refresh endpoint works
- refresh token is persisted and rotated
- cookie contract works locally

### Milestone C

- logout revokes refresh token
- integration tests cover the full auth lifecycle
- schema is managed by Flyway, not `create-drop`

## Definition of Done

You are done only when all of the following are true:

- the backend compiles and tests pass
- registration persists a valid user record
- login returns a short-lived access token
- refresh token is stored server-side and delivered via secure cookie strategy
- protected endpoints reject missing/invalid/expired bearer tokens
- refresh rotates tokens and rejects revoked/expired/reused ones
- logout revokes refresh token server-side
- auth schema is migration-managed
- API contract is documented
- error responses are deliberate and consistent

## Repo-Specific Files You Should Review First

- `backend/src/main/java/backend/service/auth/AuthService.java`
- `backend/src/main/java/backend/config/SecurityConfig.java`
- `backend/src/main/resources/application.properties`
- `backend/src/main/java/backend/controller/AuthController.java`
- `backend/src/main/java/backend/entity/User.java`
- `backend/src/main/java/backend/entity/RefreshToken.java`
- `backend/src/main/resources/db/migration/V1__setup.sql`
- `docs/architecture/API-docs.md`
- `docs/security/SECURITY.md`

## Practical Next Move

Start with only these three actions:

1. document the auth API contract
2. fix compile baseline
3. redesign refresh-token persistence before writing refresh logic

If you reverse that order, you will end up rewriting the auth flow twice.

## Immediate Flyway Cleanup

For this repository specifically, the canonical Flyway path should be:

- `backend/src/main/resources/db/migration`

Earlier repository state had two migration locations:

- `backend/migration/V1__.sql`
- `backend/src/main/resources/db/migration/V1__setup.sql`

Only the second location is the default Spring Boot / Flyway classpath location.

Do this in order:

- [x] Keep `backend/src/main/resources/db/migration` as the only source of truth
- [x] Remove or stop using `backend/migration/V1__.sql`
- [x] Make sure the kept migration includes the `refresh_token` table
- [x] Make sure `refresh_token.user_id` has a foreign key to `app_user(id)`
- [x] Stop using `spring.jpa.hibernate.ddl-auto=create-drop`
- [x] Switch to Flyway-managed schema startup

Why:

- Spring Boot documents the default Flyway location as `classpath:db/migration`
- `backend/migration` is not that location unless you explicitly configure `spring.flyway.locations`
- right now Hibernate schema generation is hiding migration drift

Read:

- Spring Boot database initialization / Flyway: https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html

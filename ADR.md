# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: Done
- Estimated effort: 7 days
- Actual effort: 14 days
- Started: 2026-04-13
- Last updated: 2026-06-03

### Summary

This workstream covers the core backend data model for the e-commerce platform. The current entity model defines account identity, guest identity, catalog, cart, order, payment, review, inventory, and refresh-token relationships before larger service logic is built on top.

### Decisions Finalized

#### Account And Identity

- `User` maps to `app_user` and is the registered account root.
- `GuestUser` maps to `guest_user` and is modeled separately from registered `User`.
- `User` to `Profile` is `OneToOne`, with `User` as the owning side through `profile_id`.
- `User` to `Address` is `OneToOne`, with `User` as the owning side through `address_id`.
- `User` to `Authority` is `OneToOne`, with `User` as the owning side through `authority_id`.
- `Authority` is the inverse side of the user-authority relationship through `mappedBy = "authority"`.
- `User` to `RefreshToken` is `OneToMany` / `ManyToOne`, with `RefreshToken` as the owning side through `user_id`.

#### Orders, Cart, And Payment

- `User` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `user_id`.
- `GuestUser` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `guest_user_id`.
- `Order` to `OrderItem` is `OneToMany` / `ManyToOne`, with `OrderItem` as the owning side through `order_id`.
- `Order` to `Payment` is `OneToOne`, with `Order` as the owning side through `payment_id`.
- `Cart` to `CartItem` is `OneToMany` / `ManyToOne`, with `CartItem` as the owning side through `cart_id`.

#### Catalog, Inventory, And Reviews

- `Inventory` to `Product` is `OneToMany` / `ManyToOne`, with `Product` as the owning side through `inventory_id`.
- `Product` to `OrderItem` is `OneToMany` / `ManyToOne`, with `OrderItem` as the owning side through `product_id`.
- `Product` to `CartItem` is `OneToMany` / `ManyToOne`, with `CartItem` as the owning side through `product_id`.
- `Product` to `Review` is `OneToMany` / `ManyToOne`, with `Review` as the owning side through `product_id`.
- `Product` to `Category` is modeled from `Category` as `ManyToOne` through `product_id`.
- `Product` embeds `Dimension`; `Dimension` is value data, not a separate entity relationship.
- `Review` can belong to either a registered `User` through `user_id` or a `GuestUser` through `guest_user_id`.

#### Cleanup Decisions

- Duplicate controller methods were removed.
- DTO constructor annotations were removed from DTOs without fields.

### Progress

#### Completed

- [x] Finalize `Order` associations with `OrderItem`
- [x] Review associations with `Product` and `User`
- [x] `Cart` holds `CartItem`
- [x] Map `Payment` to `Order` with `Order` as the owning side
- [x] Rework several relationships toward clearer `OneToMany` / `ManyToOne` mappings
- [x] Finalize `Review` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Complete all required entity fields
- [x] Complete `User` fields
- [x] Complete `Profile` fields
- [x] Complete `Profile` missing fields
- [x] Complete `User` missing fields
- [x] Complete `RefreshToken` missing fields

### Notes

## [SC-2] Full-Stack Login Flow

- Status: Done
- Branch reviewed: `feature/full-stack-login-flow/SC-2`
- Estimated effort: 4 days
- Started: 2026-04-22
- Last updated: 2026-06-03

### Summary

This workstream built the first complete email/password authentication path across backend and frontend. The finished PR-2 flow covers registration, login, JWT access token issuing and validation, refresh-token cookie rotation, frontend API contracts, auth state, protected routing, and the first supporting tests/docs.

### Modules Completed

#### Backend Security Foundation

- Removed default `formLogin` direction and moved toward a custom frontend login flow.
- Added `SecurityConfig` with Spring Security filter chain, CORS, CSRF disabled for API flow, JWT resource server validation, and protected default routes.
- Added `AuthenticationManager` using `DaoAuthenticationProvider`, `UserDetailsService`, and BCrypt password hashing.
- Added `JwtProperties` for externalized access-token secret, access expiry, and refresh expiry configuration.
- Added `JwtEncoder` and `JwtDecoder` beans using Nimbus JWT infrastructure.

#### User Authentication Pipeline

- Added `LoginRequest`, `LoginResponse`, `SignUpRequest`, `SignUpResponse`, `AuthResponse`, and refresh-token DTOs.
- Added `JpaUserDetailsService` lookup by email or username.
- Added `SecurityUser` as the adapter between the persisted `User` entity and Spring Security `UserDetails`.
- Added `AuthService.register()` with duplicate-email handling, password hashing, user creation, and signup response.
- Added `AuthService.login()` using `AuthenticationManager.authenticate(...)` and returning a bearer access token.
- Added `AuthController` endpoints for register, login, refresh, logout, and authenticated demo verification.
- Added `GlobalExceptionHandler` handling duplicate registration failures with structured API errors.

#### JWT Access Token Flow

- Added `JwtTokenService` for access-token generation on login and refresh.
- Access tokens include core claims: subject, issued-at, expiry, and token id.
- Backend validates bearer access tokens through the configured JWT resource server.
- Frontend sends bearer access tokens when fetching authenticated user data.

#### Refresh Token Flow

- Added `RefreshToken` entity, repository, service, generator, and Flyway migration support.
- Refresh tokens are generated from 32 secure random bytes.
- Raw refresh tokens are URL-safe Base64 encoded for transport.
- Stored refresh tokens are SHA-256 hashed instead of storing the raw browser token.
- Login issues an initial refresh token in an HTTP-only cookie.
- Refresh endpoint reads the cookie, validates the stored token hash, rotates the refresh token, and returns a new access token.
- Refresh-token family id was added so replay/reuse handling can revoke a whole token family.
- Expired refresh tokens are marked expired and revoked before replacement credentials are issued.
- Logout revokes the presented refresh token on the backend.

#### Database And Migration Support

- Reworked Flyway setup for the base authentication-related entities and relationships.
- Added refresh-token persistence fields including token hash, expiry/revocation timestamps, user relationship, and family id.
- Adjusted user, guest user, order, and review fields needed by the authentication and identity model.

#### Frontend Foundation

- Added Vite, React, TypeScript, Tailwind setup, routing, and auth-related frontend structure.
- Added login, registration, home, dashboard, cart, market, and product route foundations.
- Added `frontend/src/auth/types.ts` request/response contracts for login, register, refresh, problem details, and auth result unions.
- Added `frontend/src/auth/api.ts` API client functions for login, register, refresh, and authenticated user data fetches.
- Added discriminated `kind` fields to simplify frontend success/error narrowing after HTTP responses.
- Added frontend handling for failed HTTP responses, network errors, loading states, success messages, and error messages.
- Added login and register page validation for basic input length and password confirmation behavior.
- Added successful login redirect to `/dashboard` and registration redirect back to `/login`.

#### Frontend Auth State And Routing

- Added `AuthProvider` as the in-memory authenticated session owner.
- Added auth context methods for login and logout state transitions.
- Added `PrivateRoute` to guard dashboard access based on the authenticated session.
- Kept the access-token session in React state instead of browser local storage for this stage.

#### Documentation And Verification

- Added and reorganized security, API, testing, and frontend workflow documentation.
- Added OpenAPI and testing planning documents for later agentic workflows.
- Added basic backend tests around auth, JWT, refresh token, and request validation behavior.
- Updated ADR documentation at the end of PR-2 to prepare the SC-3 security hardening branch.

### Completed Checklist

- [x] Backend login endpoint authenticates email/username plus password.
- [x] Backend registration endpoint creates accounts and hashes passwords.
- [x] Spring Security authenticates through `UserDetailsService` and `AuthenticationManager`.
- [x] JWT signing and validation infrastructure is wired.
- [x] Access token is returned on login.
- [x] Refresh token is issued as an HTTP-only cookie on login.
- [x] Refresh endpoint rotates refresh token and returns a new access token.
- [x] Refresh-token family id exists for replay/reuse revocation behavior.
- [x] Frontend auth API client, types, and result unions are defined.
- [x] Login and registration pages call backend endpoints.
- [x] Auth provider stores authenticated session in memory.
- [x] Private dashboard route redirects unauthenticated users to login.
- [x] Login redirects authenticated users to dashboard.
- [x] Basic validation, loading, success, and error states exist in login/register UI.
- [x] Foundational tests and security/API docs were added.

### Carried Forward To SC-3

- [ ] Revoke or expire old refresh-token families when a new login creates a new session family.
- [ ] Verify refresh-token rotation from the dashboard/frontend runtime path.
- [ ] Harden logout so the browser refresh cookie is cleared as well as backend token state.
- [ ] Add role/authority correctness and backend route enforcement.
- [ ] Decide final JWT subject and role-claim strategy.
- [ ] Review production cookie settings such as `Secure`, `SameSite`, and environment-specific behavior.
## [SC-3] Security

- Status: In progress
- Current branch: `feature/security-oauth-roles/SC-3`
- Current module task: `SC-3.1` Google OAuth, roles, and authority hardening
- Why this is next: Google OAuth, JWT role claims, refresh token behavior, password reset, CAPTCHA, and optional 2FA all depend on a stable account identity and authorization model.

### SC-3.1 Google OAuth, Roles, And Authority

This workstream is currently building the authority and role foundation that Google OAuth will depend on. The branch is not a finished Google OAuth implementation yet.

#### Current Branch / PR Snapshot

- Registration creates an `Authority` row with `Role.USER`.
- `User` owns the `Authority` relationship through `app_user.authority_id`.
- Flyway migration adds `app_user.authority_id`, the foreign key to `authority.id`, and a uniqueness constraint.
- Login authenticates through `AuthenticationManager` and reads the authenticated `SecurityUser` principal.
- Login response includes an `authority` string from the authenticated user's role.
- Frontend registration response type includes `authority`.
- Spring Security currently permits login, register, and refresh routes; all other routes require authentication.
- Refresh token rotation exists on the backend and still needs frontend/dashboard verification.

#### Immediate Formatting / Alignment Decisions

- [x] Keep authority ownership aligned as `User -> Authority`.
- [x] Create `Role.USER` authority during registration.
- [x] Return role/authority information in backend login DTO for frontend UX.
- [x] Add frontend authority type for registration response.
- [ ] Add `authority` to the frontend login response type so it matches the backend response.
- [ ] Replace the current comma-separated `getAuthorities()` value with one role-derived Spring authority.
- [ ] Decide whether `SecurityConfig` should enforce role-specific routes now or only require authentication until admin/user screens exist.
- [ ] Decide whether JWT `sub` should stay as username/email or move to immutable user id.
- [ ] Add coarse role claim to JWT only after the stale-role tradeoff is accepted.
- [ ] Decide the exact frontend guest-user model before treating unauthenticated visitors as `GUEST_USER`.
- [ ] Add real Google OAuth entry points only after the local role model is consistent.

#### Suggested Build Order

1. `SC-3.1` Google OAuth, roles, and authority hardening - ongoing
2. `SC-3.2` token revocation dashboard verification - not started
3. `SC-3.3` password recovery and reset via email - not started
4. `SC-3.4` CAPTCHA - not started
5. `SC-3.5` optional user-enabled 2FA - not started

### Branch Naming For Security Work

## [SC-4] Endpoints

## [SC-5] Storing into database and frontend-backend flow

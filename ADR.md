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

## [SC-2] Full-Stack Login Flow - 
### Modules 
- Spring Security configuration for authentication with JWT
- Signing and Validating JWTs with nimbusJwtEncoder and NimbusJwtDecoder
- JwtTokenService and JwtEncoder, JwtDecoder beans utility methods for generating, signing and validating jwt tokens using Authentication object on login and User on refresh
- Refresh Token(session id) full flow
- Full Frontend Foundational Architecture
- LoginPage and Registration Page
- Authenticated Pipeline with CreateContext and ProtectedRoutes foundation

- Status: Done
- Estimated effort: 4 days
- Started: 2026-04-22
- Last updated: 2026-05-28
- 
#### Completed

- [x] Frontend endpoints ready, types and functions defined
- [x] Backend entities fully formed and adjusted
- [x] UserDetails and UserDetailsService methods overode
- [x] Endpoints created on the controller level
- [x] Configuration properties configure secrets in JwtProperties
- [x] Rewrote the entire Flyway migrations table for base entities
- [] Old refresh tokens should be revoked after a new login
- [] JWT token needs to be stored in memory in the pipeline first
- [x] UI - need a redirect after a successful login to dashboard
- [x] Check for bugs such as await missing etc

#### Remaining
- [x] login with email/username and password
- [x] implement methods on service level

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

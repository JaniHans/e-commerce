# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: Done
- Estimated effort: 7 days
- Actual effort: 14 days
- Started: 2026-04-13
- Last updated: 2026-04-22

### Summary

This workstream covers the core backend data model for the e-commerce platform. The current focus is on getting entity relationships, ownership, and field design into a coherent state before building more service logic on top.

### Decisions Finalized

- `User` to `Order` is `OneToMany` / `ManyToOne`.
- `Order` is the owning side of the `User` relationship and holds `user_id` as the foreign key.
- `Order` to `OrderItem` is `OneToMany` / `ManyToOne`.
- `Cart` to `CartItem` is `OneToMany` / `ManyToOne`.
- `Review` belongs to one `Product` and one `User`.
- `Order` to `Payment` is `OneToOne`, with `Order` as the owning side via `payment_id`.
- `Product` to `OrderItem and CartItem` is `OneToMany`, but `Product` do not hold `CartItems and OrderItems`
- `User` to `Authority` is `OneToOne` with `User` the owning side.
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

- Status: Not started
- Recommended next module task: `SC-3.1` email/password and OAuth hardening after the login flow exists
- Why this should be next: JWT, refresh token rotation, revocation, password reset, and optional 2FA all depend on a stable authentication flow and clear user identity lifecycle

### Suggested Build Order

1. `SC-3.1` Google OAuth - not started 
 - When registering completed
 - in services set User, 
 - while logging in, send the frontend authority field as "user" 
 - and as guest user if not logged in , 
 - add type to TS
2. `SC-3.2` token revocation – done on backend, frontends haven't tested in Dashboard
3. `SC-3.3` password recovery and reset via email - not started
4. `SC-3.4` CAPTCHA - not started
5. `SC-3.5` optional user-enabled 2FA - not started



### Branch Naming For Security Work

## [SC-4] Endpoints

## [SC-5] Storing into database and frontend-backend flow

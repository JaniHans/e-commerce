# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: In progress
- Estimated effort: 7 days
- Started: 2026-04-13
- Last updated: 2026-04-17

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
- Duplicate controller methods were removed.
- DTO constructor annotations were removed from DTOs without fields.

### Progress

#### Completed

- [x] Finalize `Order` associations with `OrderItem`
- [x] Review associations with `Product` and `User`
- [x] `Cart` holds `CartItem`
- [x] Map `Payment` to `Order` with `Order` as the owning side
- [x] Rework several relationships toward clearer `OneToMany` / `ManyToOne` mappings

#### Remaining

- [x] Finalize `Review` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [ ] Complete all required entity fields
- [ ] Complete `User` fields
- [x] Complete `Profile` fields
- [ ] Complete `Profile` missing fields
- [ ] Complete `User` missing fields
- [x] Complete `RefreshToken` missing fields

### Notes

- Overall progress is a rough estimate, not a strict percentage.
- The relationship backbone is much clearer than before, but several entities still need field-level completion and cleanup.
## [SC-2] Full-Stack Login Flow

- Status: Planned
- Recommended next module task after `SC-1`: build one thin end-to-end authentication slice before the wider security module
- Why this should be next: it gives a real frontend-backend-database flow to test before adding JWT, refresh rotation, revocation, CAPTCHA, and 2FA

### Summary

This workstream is the smallest useful vertical slice for authentication. The goal is to prove that a user can move through a real login flow from the frontend to the backend and database, then reach a minimal authenticated page.

This module is intentionally simpler than the later security module. It is meant to make the auth flow visible and testable before the harder hardening work begins.

### Scope

- minimal signup and login request flow
- real `User` persistence in the database
- backend responses for success and failure cases
- frontend auth state wired to backend responses
- one minimal protected frontend page
- one route wrapper or guard for authenticated pages
- development-only logging to observe request and response flow

### Suggested Build Order

1. `SC-2.1` finish the minimum required `User` fields and auth DTO shape
2. `SC-2.2` build the backend signup and login endpoints
3. `SC-2.3` connect the frontend login form to the backend
4. `SC-2.4` create a minimal authenticated page such as `Account` or `Protected Test`
5. `SC-2.5` add a basic route wrapper or guard for authenticated pages
6. `SC-2.6` add development-only request, response, and auth-state logging

### Notes

- the authenticated page can be intentionally simple because its main job is to prove that protected routing and auth state propagation work
- dev-only logging is useful for learning the flow step by step, but sensitive values should not remain in long-term logs
- this module should use the real database-backed user model, not a fake or detached mock auth flow
- password hashing should still be present even in the thin slice

### Branch Naming For Login Flow Work

- Module integration branch: `module/auth-flow/SC-2`
- Feature branch for auth data and DTO shape: `feature/auth-flow/data-model/SC-2.1`
- Feature branch for backend signup and login endpoints: `feature/auth-flow/backend-login/SC-2.2`
- Feature branch for frontend login integration: `feature/auth-flow/frontend-login/SC-2.3`
- Feature branch for minimal protected page: `feature/auth-flow/protected-page/SC-2.4`
- Feature branch for auth wrapper or guard: `feature/auth-flow/route-guard/SC-2.5`
- Feature branch for development logging and request tracing: `feature/auth-flow/dev-logging/SC-2.6`

Naming intent:

- `module/auth-flow/SC-2` is the integration branch for the full-stack login slice
- `feature/auth-flow/.../SC-*` branches are short-lived branches for one concrete task
- feature branches should open PRs into `module/auth-flow/SC-2`
- once the flow is coherent, `module/auth-flow/SC-2` can open a PR into the main development branch
- include the ADR task id such as `SC-2.3` in the branch name so the branch maps directly to the work item

## [SC-3] Security

- Status: Not started
- Recommended next module task: `SC-3.1` email/password and OAuth hardening after the login flow exists
- Why this should be next: JWT, refresh token rotation, revocation, password reset, and optional 2FA all depend on a stable authentication flow and clear user identity lifecycle

### Suggested Build Order

1. `SC-3.1` email/password and OAuth
2. `SC-3.9` input validation for auth forms
3. `SC-3.3` JWT
4. `SC-3.4` access tokens stored in memory
5. `SC-3.5` refresh token rotation with single-use validation
6. `SC-3.6` token revocation
7. `SC-3.7` password recovery and reset via email
8. `SC-3.2` CAPTCHA
9. `SC-3.8` optional user-enabled 2FA

### Branch Naming For Security Work

- Module integration branch: `module/security/SC-3`
- Feature branch for login and OAuth hardening: `feature/security/login/SC-3.1`
- Feature branch for CAPTCHA: `feature/security/captcha/SC-3.2`
- Feature branch for JWT: `feature/security/jwt/SC-3.3`
- Feature branch for in-memory access token handling: `feature/security/access-token-memory/SC-3.4`
- Feature branch for refresh token rotation: `feature/security/refresh-token-rotation/SC-3.5`
- Feature branch for token revocation: `feature/security/token-revocation/SC-3.6`
- Feature branch for password reset: `feature/security/password-reset/SC-3.7`
- Feature branch for optional 2FA: `feature/security/2fa/SC-3.8`
- Feature branch for auth validation: `feature/security/auth-validation/SC-3.9`

Naming intent:

- `module/security/SC-3` is the integration branch for the whole security module
- `feature/security/.../SC-*` branches are short-lived branches for one concrete task
- feature branches should open PRs into `module/security/SC-3`
- once the module is coherent, `module/security/SC-3` can open a PR into the main development branch
- keep the domain path readable and use the final segment to highlight the ADR task id
- include the ADR task id such as `SC-3.1` in the branch name so the branch maps directly to the work item

### Resource Map

- [ ] email/password and OAuth - [SC-3.1]
  Start here:
  [Username/Password Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/index.html),
  [Password Storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html),
  [OAuth 2.0 Login](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/),
  [Spring Boot and OAuth2 guide](https://spring.io/guides/tutorials/spring-boot-oauth2/)
  Focus: finish one clean local login flow first, then wire in Google OAuth against the same user model.

- [ ] CAPTCHA - [SC-3.2]
  Start here:
  [reCAPTCHA developer guide](https://developers.google.com/recaptcha/intro),
  [Verify the user's response](https://developers.google.com/recaptcha/docs/verify),
  [OWASP Authentication Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
  Focus: add this after your core login flow exists, usually on signup, login abuse detection, or password-reset request endpoints.

- [ ] JWT - [SC-3.3]
  Start here:
  [OAuth 2.0 Resource Server JWT](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html),
  [RFC 7519 - JSON Web Token](https://www.rfc-editor.org/rfc/rfc7519),
  [RFC 8725 - JWT Best Current Practices](https://www.ietf.org/rfc/rfc8725.html)
  Focus: decide early whether JWT is only for API access tokens or whether you are trying to make it your whole session model.

- [ ] Access tokens stored in memory - [SC-3.4]
  Start here:
  [OWASP JSON Web Token for Java Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html),
  [OWASP HTML5 Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/HTML5_Security_Cheat_Sheet.html),
  [Spring Security CSRF for SPAs](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
  Focus: do this only after your JWT flow exists. This is mainly a browser storage and frontend-backend integration decision.

- [ ] Refresh token rotation is implemented with single use validations - [SC-3.5]
  Start here:
  [RFC 9700 - OAuth 2.0 Security Best Current Practice](https://www.rfc-editor.org/rfc/rfc9700),
  [RFC 6749 - OAuth 2.0 Authorization Framework](https://datatracker.ietf.org/doc/rfc6749/),
  [Spring Authorization Server token settings](https://docs.spring.io/spring-authorization-server/docs/current/api/org/springframework/security/oauth2/server/authorization/settings/ConfigurationSettingNames.Token.html)
  Focus: if you rotate refresh tokens, the old token must become invalid as soon as a new one is issued and used.

- [ ] Token revocation mechanism is in place for both access and refresh tokens - [SC-3.6]
  Start here:
  [RFC 7009 - OAuth 2.0 Token Revocation](https://datatracker.ietf.org/doc/html/rfc7009),
  [Spring Authorization Server configuration model](https://docs.spring.io/spring-authorization-server/reference/2.0/configuration-model.html),
  [OWASP JSON Web Token for Java Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html)
  Focus: for self-issued JWTs, this usually means a server-side denylist or token version strategy, not just deleting something in the client.

- [ ] Password recovery and reset functionality via email is implemented - [SC-3.7]
  Start here:
  [OWASP Forgot Password Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html),
  [Sending Email](https://docs.spring.io/spring-boot/reference/io/email.html),
  [One-Time Token Login](https://docs.spring.io/spring-security/reference/servlet/authentication/onetimetoken.html)
  Focus: use single-use, expiring tokens and generic responses so the endpoint does not leak whether an email exists.

- [ ] 2FA auth as an optional user enabled feature - [SC-3.8]
  Start here:
  [Multi-Factor Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/mfa.html),
  [OWASP Multifactor Authentication Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html),
  [RFC 6238 - TOTP](https://www.rfc-editor.org/rfc/rfc6238)
  Focus: make this opt-in only after login, reset, and token lifecycle flows are already stable.

- [ ] Input validation both client and server side for auth forms - [SC-3.9]
  Start here:
  [Java Bean Validation](https://docs.spring.io/spring-framework/reference/core/validation/beanvalidation.html),
  [Spring MVC Validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-config/validation.html),
  [OWASP Input Validation Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Input_Validation_Cheat_Sheet.html)
  Focus: pair annotation-based validation with semantic checks such as password confirmation, duplicate email checks, and normalized login identifiers.

## [SC-4] Endpoints

## [SC-5] Storing into database and frontend-backend flow

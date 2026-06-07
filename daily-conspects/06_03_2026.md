# Yesterday Revisit: Authority, Ownership, SecurityUser, And Flyway

Use this document to crystallize the authority-remake work after a break. The goal is not to memorize syntax. The goal is to remember the mental model.

## 1. JPA Owning Side

Current mapping direction:

```java
@OneToOne
@JoinColumn(name = "authority_id")
private Authority authority;
```

This means:

- `User.authority` is the owning side.
- `app_user.authority_id` is the foreign-key column.
- The `app_user` table points to `authority.id`.
- The database relationship is persisted through the owning side.

Important rule:

- The side with `@JoinColumn` owns the relationship.
- The owning side is the side that writes the foreign key.
- The inverse side with `mappedBy` mirrors the relationship but does not write the foreign key.

So with the current model, this is the important persistence direction:

```text
user -> authority
```

Setting only this:

```text
authority -> user
```

does not write `app_user.authority_id`, because `Authority.user` is the inverse side.

## 2. Do You Need `authority.setUser(user)`?

For database persistence:

- `user.setAuthority(authority)` is required because `User` owns the FK.
- `authority.setUser(user)` is not required to write the FK.

For clean in-memory object graph:

- Setting both sides can still be useful.
- It keeps Java navigation consistent inside the same transaction/request.

Mental model:

```text
Owning side = database truth
Inverse side = Java navigation mirror
```

## 3. Flyway Migration For The Owning Side

The database needs to match the Java owner-side mapping:

```text
app_user.authority_id -> authority.id
```

Correct shape:

```sql
ALTER TABLE app_user
    ADD COLUMN authority_id UUID;

ALTER TABLE app_user
    ADD CONSTRAINT fk_app_user_authority
    FOREIGN KEY (authority_id)
    REFERENCES authority (id);

ALTER TABLE app_user
    ADD CONSTRAINT uc_app_user_authority
    UNIQUE (authority_id);
```

Meaning:

- `ALTER TABLE app_user`: change the `app_user` table.
- `ADD COLUMN authority_id UUID`: add the column that will hold the authority id.
- `ADD CONSTRAINT fk_app_user_authority`: add a named database rule.
- `FOREIGN KEY (authority_id)`: this rule applies to `app_user.authority_id`.
- `REFERENCES authority (id)`: the value must exist in `authority.id`.
- `UNIQUE (authority_id)`: no two users can point to the same authority row.

Why both FK and UNIQUE?

```text
FOREIGN KEY = referenced authority row must exist
UNIQUE = same authority row cannot be reused by multiple users
```

Together they make the relationship one-to-one at the database level.

Without `UNIQUE`, the database would allow:

```text
user A -> authority 1
user B -> authority 1
user C -> authority 1
```

That is many-to-one, not one-to-one.

## 4. What `CONSTRAINT pk_authority PRIMARY KEY (id)` Means

This line:

```sql
CONSTRAINT pk_authority PRIMARY KEY (id)
```

means:

- create a database rule named `pk_authority`
- the rule says `authority.id` is the primary key
- `id` uniquely identifies each authority row
- `id` cannot be null
- no two authority rows can have the same `id`
- other tables can reference `authority(id)` safely

That is why the foreign key should reference:

```sql
REFERENCES authority (id)
```

not:

```sql
REFERENCES authority (id, google_authorized, role, user_id)
```

The second version tries to reference a four-column combination that is not declared as a primary key or unique key.

## 5. Optional, `get()`, And Query Count

This line performs the database query:

```java
Optional<User> user = userRepository.findUserByEmail(result.getName());
```

Calling `user.get()` multiple times does not itself perform multiple database queries. It reads from the same `Optional` reference.

The real issue was not query count. The issue was identity ambiguity:

- login accepts `userNameOrEmail`
- `result.getName()` can be username or email
- `findUserByEmail(result.getName())` assumes email
- that breaks if the authenticated principal name is username

Better model:

```text
authenticate once
use authenticated principal
read stable user id from principal
avoid guessing username vs email
```

## 6. `SecurityUser` As Adapter

`SecurityUser` wraps the domain `User` and adapts it to Spring Security's `UserDetails`.

Flow:

```text
AuthService creates unauthenticated token
AuthenticationManager calls JpaUserDetailsService
JpaUserDetailsService finds User by username/email
JpaUserDetailsService returns new SecurityUser(user)
Spring verifies password
Authentication result contains SecurityUser as principal
AuthService reads user id/role from principal
```

So `SecurityUser` can have:

```java
public UUID getId()
public Role getRole()
```

These methods are not `@Override` methods because `UserDetails` does not define them. They are application-specific helper methods.

Good mental split:

```text
User = persisted account data
SecurityUser = authenticated Spring Security view of that user
Authentication result = verified principal after successful login
AuthService = uses verified principal to build response/session
```

## 7. DTO Role vs Backend Authorization

Returning the role in the login DTO is fine for frontend UX.

The frontend can use it to:

- show or hide admin navigation
- choose dashboard layout
- avoid showing actions the user cannot use

But frontend role checks are not security.

Users can:

- modify local browser state
- call backend APIs directly
- use curl/Postman
- bypass the React UI

Correct split:

```text
DTO role = frontend usability
SecurityFilterChain role checks = backend enforcement
```

If an endpoint is admin-only, the backend must enforce it.

## 8. `getAuthorities()` And `ROLE_` Naming

`SecurityUser.getAuthorities()` tells Spring Security what the authenticated user is allowed to be considered as.

Spring Security has two closely related ideas:

- authority: exact string, such as `ROLE_USER` or `READ_PRODUCTS`
- role: convenience convention that usually maps to `ROLE_` prefix

If the filter chain uses:

```java
hasRole("ADMIN")
```

Spring Security checks for:

```text
ROLE_ADMIN
```

So the clean convention is:

```text
Database enum: USER, ADMIN, GUEST_USER
GrantedAuthority: ROLE_USER, ROLE_ADMIN, ROLE_GUEST_USER
SecurityConfig: hasRole("USER"), hasRole("ADMIN")
```

Important bug to remember:

```java
return List.of(() -> "ROLE_ADMIN, ROLE_USER, ROLE_GUEST_USER");
```

This returns one authority string with commas inside it. It does not return three authorities.

Also, it gives every authenticated user the same authority. The authority should be derived from the logged-in user's persisted role.

Correct mental shape:

```text
user.getAuthority().getRole() = USER
Spring authority = ROLE_USER
```

## 9. Where `hasRole` Lives

Role-based route checks live in `SecurityConfig`, inside `authorizeHttpRequests`.

Current model:

```text
auth endpoints are public
everything else requires authentication
role does not matter yet
```

Role-based model:

```text
/api/admin/** requires ADMIN
/api/profile/** requires USER
other routes require authentication
```

Important:

- `hasRole("ADMIN")` expects `ROLE_ADMIN`.
- `hasAuthority("ADMIN")` expects exactly `ADMIN`.

Pick one convention and keep it consistent.

## 10. JWT Roles Tradeoff

There was a good concern from Stack Overflow: putting roles into JWT creates a stale authorization window.

Meaning:

```text
JWT role = authorization snapshot at token issue time
DB role = current authorization state at request time
```

If someone is demoted from admin to user, an already-issued access token can still say `ADMIN` until it expires.

Pragmatic project choice:

```text
short-lived access token with coarse role claim
revocable refresh token
admin-critical actions can later re-check DB
```

Good JWT claims:

```text
sub = immutable user id
roles = USER or ADMIN
exp = short expiry
jti = token id
```

Avoid putting fine-grained, frequently changing permissions in JWT at this stage.

## 11. Current Commit Checklist

Before committing the authority remake, verify:

- `app_user.authority_id` column exists in Flyway.
- `app_user.authority_id` references `authority.id`.
- `app_user.authority_id` is unique if the relationship is truly one-to-one.
- old `authority.user_id` schema is either intentionally kept for now or later removed.
- `SecurityUser.getId()` reads the stable user id.
- `AuthService.login()` uses `result.getPrincipal()` instead of re-querying by ambiguous email/username.
- `SecurityUser.getAuthorities()` derives one correct role authority from the user's role.
- registration creates an `Authority` with `Role.USER`.
- registration sets the owning side: `user.setAuthority(authority)`.
- login/signup DTO authority strings match the role actually created.

## 12. Immediate Next Design Decisions

These are not far-future features. They are the next alignment points before Google OAuth should become the main implementation focus.

### A. Frontend Type Contract

Current backend login response includes:

```text
authority = USER
```

The frontend login response type should explicitly model the same field before role-aware UI decisions are added.

Decision to make:

```text
Does the frontend store authority on authenticatedSession, or does it only use it for immediate redirect/layout decisions?
```

Pragmatic next step:

- align the frontend `LoginResponse` type with the backend `LoginResponse` DTO.
- avoid building role-based UI branching until the type contract is stable.

### B. Spring Authority Source

Current learning point:

```text
Spring authority must come from the logged-in user's persisted role.
```

The current placeholder shape gives one comma-separated authority string. That is useful as a learning bug, but it is not the final security model.

Decision to make:

```text
Should the first role enforcement target be route-level backend protection, or only correct JWT/DTO role plumbing first?
```

Pragmatic next step:

- first return exactly one authority from the persisted role.
- then decide which backend route actually needs `hasRole(...)`.
- do not add admin route rules before there is a concrete admin route to protect.

### C. JWT Subject And Role Claim

Current access token shape is still basic:

```text
sub = username/email-style principal
no role claim yet
```

The learned tradeoff:

```text
JWT role claim = fast coarse authorization snapshot
DB role = current source of truth
```

Decision to make:

```text
Should this project move JWT sub to immutable user id now, before adding Google OAuth?
```

Pragmatic next step:

- prefer immutable user id as the eventual `sub`.
- add coarse role claim only after accepting that role changes may be stale until access token expiry.
- keep admin-critical DB re-checks as a later hardening option, not required for the immediate branch.

### D. Guest User Meaning

There are two different ideas that should not be mixed:

```text
unauthenticated visitor = no backend principal
GUEST_USER role = authenticated or persisted identity with limited permissions
```

Decision to make:

```text
Is guest checkout meant to be anonymous frontend state, or a persisted backend guest account/session?
```

Pragmatic next step:

- keep unauthenticated visitors as unauthenticated for now.
- only use `GUEST_USER` when the backend has a real guest identity model.
- avoid sending fake guest authority from the frontend as if it were security truth.

### E. Google OAuth Entry Point

Google OAuth should attach to the same identity and authority model, not create a parallel login universe.

Decision to make:

```text
When Google login creates or links a user, which authority should be assigned and where is googleAuthorized updated?
```

Pragmatic next step:

- finish local authority consistency first.
- decide account-linking behavior for same email before adding OAuth callbacks.
- keep `googleAuthorized` as account metadata, not as a replacement for role authorization.

## Self-Check Questions

1. Which side writes the foreign key in the current `User` / `Authority` mapping?

2. Why does a foreign key alone not make a relationship one-to-one?

3. What is the difference between returning a role in a DTO and enforcing a role in `SecurityFilterChain`?

4. Why is `result.getPrincipal()` a better source of identity than `result.getName()` for this login response?

5. Why is `"ROLE_ADMIN, ROLE_USER, ROLE_GUEST_USER"` one authority, not three?

6. If `hasRole("ADMIN")` is used, what exact authority string must exist?

7. Why is an immutable user id better than username/email as a JWT subject?

8. If `user.getAuthority()` is null during login, is that bad credentials or broken server-side account state?

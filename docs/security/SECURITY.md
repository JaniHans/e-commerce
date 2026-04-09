# JWT Access Token Security Analysis

## Observed Issue

The application currently uses a single JWT access token as the user's login credential. After a successful login, the frontend stores the token in browser `localStorage` and sends it on each protected API request using the `Authorization: Bearer <token>` header. The backend validates the JWT by checking that the token signature is valid and that the token has not passed its `exp` expiry timestamp.

The important security issue is that this token is long-lived and not revocable by default. If a user logs in once, receives token A, then logs in again and receives token B, token A still works until its own expiry time. A new login does not automatically invalidate the previous JWT. Logout also does not invalidate token A on the server if logout only removes the token from `localStorage`. It only removes the token from that browser instance. If the old token was copied, leaked, or stolen before logout, it can still be used until expiry.

This behavior is not a bug in the JWT parser. It is a consequence of using stateless JWT access tokens without server-side session tracking or revocation. The "old" JWT is still a valid credential from the server's point of view if its signature is correct and its `exp` time has not passed. The backend is not checking whether this is the newest token for that user; it is only checking whether the presented token is valid on its own. Therefore an older copied JWT can still authenticate API requests and let the user reach protected pages until it expires, unless the backend also checks a denylist, session table, token version, or similar revocation state.

## Why JWT Revocation Is Not Built In

A JWT is self-contained. It normally carries claims such as:

```json
{
  "sub": "1",
  "iat": 1775554046,
  "exp": 1775640446
}
```

The backend can validate the token without looking it up in a database. It verifies the cryptographic signature to prove the token was issued by the backend, then checks that the expiration time is still in the future. If both checks pass, the request is authenticated.

That stateless design is convenient and fast, but it creates a revocation problem. The backend does not automatically remember every JWT it has issued. Therefore it has no automatic way to know that a specific token should no longer be accepted after logout, password change, account compromise, or a newer login. Unless the server stores additional revocation state, the token remains valid until `exp`.

In this setup, a JWT behaves like a temporary bearer credential. Whoever has it can use it. The backend does not know whether the request came from the original browser, Postman, a copied curl command, or an attacker who stole the string.

## How Expiry Actually Works

JWT expiry is checked only when the backend receives a request. There is no background process that "logs out" the token at the exact expiry moment. For example:

```text
10:00 token issued, exp = 10:15
10:05 request to /api/profile -> accepted
10:16 request to /api/profile -> rejected
```

If the user stays on a page after expiry and does not make a new API request, the already-rendered frontend may still be visible. The backend cannot take back data that was already returned. Expiry only prevents future backend requests from succeeding.

This matters for large data pages. If an attacker steals a token at 10:14 and uses it to fetch a large table before expiry, the backend may return that data while the token is still valid. At 10:15 the token expires, but the attacker can still scroll through the data already loaded in the browser. Short-lived tokens reduce the window for new requests, but they do not erase data already downloaded. Sensitive endpoints should therefore avoid returning excessive data in one response. Pagination, authorization checks, and least-data responses are still required.

## Problems With `localStorage`

Storing the access token in `localStorage` is simple, but it increases the impact of cross-site scripting. Any JavaScript running in the page origin can read:

```js
localStorage.getItem("token")
```

That includes malicious injected JavaScript if an XSS vulnerability exists. Once copied, the token can be used outside the browser until it expires or is revoked by a server-side mechanism. `localStorage` also persists across browser restarts until explicitly cleared.

For a low-risk school or demo app this may be accepted as a tradeoff, but for a real application it is not a strong default. A safer approach is to keep access tokens very short-lived and avoid storing long-lived bearer credentials in JavaScript-readable storage.

## Revocation With a Denylist

If logout must immediately invalidate the current access token, the backend needs server-side revocation. A common method is a denylist:

```text
revoked_tokens
--------------
token_hash or jti
expires_at
revoked_at
user_id
```

The logout flow becomes:

```text
1. Frontend calls POST /api/auth/logout with Authorization: Bearer <access token>.
2. Backend extracts a token identifier, preferably the JWT `jti` claim, or hashes the raw token.
3. Backend stores that identifier in the revoked token table/cache until the JWT's natural expiry time.
4. Frontend removes the token from localStorage or memory.
5. Every protected request checks signature, expiry, and "not revoked".
```

Do not store raw JWTs in the denylist if avoidable. Store a hash or a `jti` value. The `expires_at` column is important because revoked entries only need to exist until the original token would have expired anyway. After that, cleanup can delete them.

The downside is that validation is no longer fully stateless. Every protected request must check the denylist, usually through a database or cache such as Redis. That is the price of immediate access-token logout.

An alternative is a per-user or per-session token version. The JWT includes a version claim, and the backend stores the current valid version for the user/session. Logout or password change increments the version, and old tokens are rejected. This is efficient for revoking all tokens for a user, but less precise if you need to revoke only one device/session.

## Short-Lived Access Tokens

A better baseline is to reduce the access token lifetime. For example, an access token can expire after 5-15 minutes instead of 24 hours. The token is still sent on normal API requests:

```http
Authorization: Bearer <access_token>
```

The backend validates it on every protected request:

```text
1. Is the signature valid?
2. Is the `exp` claim still in the future?
3. Is the token not revoked, if revocation is implemented?
4. Is the user authorized for this resource?
```

With access-token-only authentication, once the token expires the user must log in again. This is simple and reasonably secure, but the user experience can be poor because users are forced back to the login page frequently.

The frontend should also handle expired tokens cleanly. When the backend returns `401` or `403` because the token is invalid or expired, the frontend should clear local auth state and redirect to login. The frontend may decode the JWT `exp` claim to avoid showing protected screens with an expired token, but the backend must remain the source of truth. Client-side expiry checks are only a user-experience improvement, not security.

## Refresh Token Flow

Refresh tokens solve the usability problem caused by short-lived access tokens. The user logs in once and receives:

```text
access token: short-lived JWT, used for normal API requests
refresh token: longer-lived credential, used only to get a new access token
```

A secure pattern is:

```text
1. User logs in with email and password.
2. Backend returns a short-lived access token in the response body.
3. Backend sets a refresh token in an HttpOnly, Secure, SameSite cookie.
4. Frontend sends the access token on API requests.
5. If the access token expires, the API returns 401.
6. Frontend calls POST /api/auth/refresh.
7. Browser automatically sends the refresh cookie.
8. Backend validates the refresh token and issues a new short-lived access token.
9. Frontend retries the original request.
```

The refresh token should not be readable by JavaScript. That is why it is commonly stored in an `HttpOnly` cookie:

```http
Set-Cookie: refresh_token=<random_value>; HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh
```

`HttpOnly` means JavaScript cannot read it through `document.cookie`. `Secure` means it is sent only over HTTPS. `SameSite` reduces cross-site request risk. The cookie path can also be restricted so the refresh token is only sent to the refresh endpoint.

The refresh token should usually be an opaque random value, not necessarily a JWT. The backend stores only a hash of the refresh token in a database, similar to password storage principles. The database record can include:

```text
id
user_id
token_hash
created_at
expires_at
revoked_at
replaced_by_token_id
user_agent
last_used_at
```

On logout, the backend revokes the refresh token and clears the cookie. This prevents the browser from silently obtaining new access tokens. The current access token may still work until its short expiry, unless access-token denylisting is also implemented. This is why access tokens are kept short.

## Refresh Token Theft and Rotation

A stolen refresh token is powerful. If an attacker obtains the actual refresh token value, they may be able to call the refresh endpoint and receive new access tokens. The security benefit comes from making the refresh token harder to steal and easier to revoke than a long-lived access token in `localStorage`.

Strong refresh token systems use rotation. Each time `/auth/refresh` is called:

```text
1. Backend validates the old refresh token.
2. Backend revokes the old refresh token.
3. Backend issues a new refresh token and a new access token.
4. Backend stores the new refresh token hash.
```

If an already-rotated refresh token is used again, that indicates possible token theft or replay. The backend can revoke the entire refresh-token family for that user/session and force re-login.

This gives better control than the current single-token approach. A stolen short-lived access token has a limited lifetime. A refresh token is protected in an HttpOnly cookie, tracked server-side, rotated on use, and revocable on logout, password change, or suspicious activity.

## Recommended Setup

For a production-quality setup, use:

```text
Access token:
- JWT
- 5-15 minute lifetime
- contains sub, iat, exp, jti, issuer, and audience where applicable
- sent with Authorization: Bearer <token>
- stored in memory if possible, or accepted-risk storage if the app is low risk

Refresh token:
- random opaque value
- stored as a hash in the backend database
- sent as HttpOnly, Secure, SameSite cookie
- used only at /auth/refresh
- rotated on every use
- revoked on logout, password change, and suspicious reuse
```

Also implement:

```text
- Move JWT secrets out of source-controlled config and into environment variables or secret storage.
- Add backend logout that revokes refresh tokens, and optionally access tokens.
- Add Axios response handling for 401/403 to clear auth state and redirect to login.
- Do not return massive sensitive datasets in one response; use pagination and per-request authorization.
- Prefer HTTPS-only deployment and secure cookie flags outside local development.
- Consider a token denylist or user/session token version if immediate access-token revocation is required.
```

## Summary

The main weakness is not simply that JWT is being used. The weakness is using a long-lived bearer JWT in JavaScript-readable storage without server-side revocation. In that setup, logout only deletes the local browser copy and old tokens remain usable until expiry.

The safer model is short-lived access tokens plus server-tracked refresh tokens. Access tokens limit the damage window for normal API access. Refresh tokens preserve user experience by issuing new access tokens without forcing a full login every few minutes. Server-side refresh-token storage, rotation, and revocation provide the control that stateless JWT access tokens do not have by themselves.

## DEEP DIVE

In the Spring Security setup, the JWT service is not merely checking that the token is in the right text format. It is doing a stronger cryptographic check, but that check is still different from checking server-side session state.

A request arrives with:

```http
Authorization: Bearer eyJ...
```

The JWT filter reads the `Authorization` header, strips the `Bearer ` prefix, and passes the raw JWT to `jwtService.isTokenValid(token)`. The JWT service parses the token using the backend signing secret. Internally this means the JWT library verifies that the token signature matches the header and payload:

```text
JWT = base64url(header) + "." + base64url(payload) + "." + signature

server recalculates:
HMAC(header.payload, jwt.secret)

if recalculated signature != JWT signature:
    reject
```

This matters because an attacker cannot simply invent a token like `{ "sub": "1", "exp": "tomorrow" }` unless they know the server's signing secret. The signature prevents client-side tampering with the user id or expiry date.

After signature verification, the service checks that the `exp` claim is still in the future. In practice, the current validation means:

```text
1. Is this a parseable signed JWT?
2. Was it signed with this backend's secret?
3. Is the expiry timestamp still in the future?
```

If those checks pass, the filter extracts the user id from the JWT `sub` claim and creates a `UsernamePasswordAuthenticationToken`. It then places that object into `SecurityContextHolder`. From that point onward, Spring Security treats the current request as authenticated. Controllers can then use `@AuthenticationPrincipal Long currentUserId` and receive the user id from the token.

The missing security question is not "is the token format valid?" The missing question is "should this still-issued token still be accepted for this user right now?" The current stateless validation does not ask:

```text
- Is this the newest token for the user?
- Did the user log out after this token was issued?
- Was this token issued before a password change?
- Is this token in a revoked-token table?
- Is the device/session this token belongs to still active?
```

That is why an old JWT can still work after a new login. The backend has no concept of "old" unless that concept is stored somewhere. It only sees:

```text
token A:
sub = 1
exp = tomorrow
signature = valid
=> accept

token B:
sub = 1
exp = tomorrow
signature = valid
=> accept
```

Both token A and token B are valid credentials until expiry. Logging in again created a new valid token, but it did not automatically invalidate the previous valid token. Logout also does not invalidate token A server-side if logout only removes the token from browser storage.

This is the core stateless JWT tradeoff:

```text
Stateless JWT access token:
- fast and simple
- no database/session lookup needed per request
- easy to scale across backend instances
- old valid tokens remain usable until expiry unless extra revocation state is added

Server-tracked session or JWT denylist:
- logout and password change can invalidate tokens immediately
- sessions/devices can be tracked
- stolen tokens can be revoked before expiry
- every protected request needs an extra state check
```

So the accurate conclusion is: the current backend validates signature and expiry correctly, but it does not validate revocation or session freshness. A stolen but still-unexpired JWT remains a bearer credential that the backend will accept until expiry unless a denylist, token version, session table, or refresh-token based session model is added.

## Testing 2FA With Postman

### 1. Log in normally before 2FA is enabled

`POST /api/auth/login`

Request body:

```json
{
  "userNameOrEmail": "your-email-or-username",
  "password": "your-password",
}
```

Field annotations:

- `userNameOrEmail`: required, `@NotBlank`, size `3..64`.
- `password`: required, `@NotBlank`, size `5..64`.

Expected result while 2FA is not enabled:

```json
{
  "id": "user-id",
  "accessToken": "jwt-access-token",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "message": "You are logged in",
  "status": true,
  "authority": "USER",
  "twoFactorRequired": false,
  "challengeId": null
}
```

In Postman, copy `accessToken` and set `Authorization: Bearer <accessToken>` for the account 2FA endpoints.

### 2. Start TOTP setup

`POST /api/account/2fa/totp/setup`

Headers:

- `Authorization: Bearer <accessToken>`

Request body: none.

Expected response:

```json
{
  "secret": "base32-manual-entry-secret",
  "otpauthUri": "otpauth-provisioning-uri",
  "issuer": "configured-issuer-label"
}
```

Field annotations:

- `secret`: Base32 shared secret for manual entry in Google Authenticator or another authenticator app. - use this secret to set up in the authenticator app


Add the account to the authenticator app using `secret`.

### 3. Confirm TOTP setup

`POST /api/account/2fa/totp/confirm`

Headers:

- `Authorization: Bearer <accessToken>` - Note important to log in again from postman to get the JWT token (previous probably expired)

Request body:

```json
{
  "code": "123456" // your authenticator APP generated code
}
```

Field annotations:

- `code`: required, `@NotBlank`, current 6-digit code from the authenticator app.

Expected response:

```json
{
  "recoveryCodes": [
    "one-time-recovery-code"
  ]
}
```

Save the recovery codes from the response. They are shown once and can be used later instead of a TOTP code.

### 4. Log in after 2FA is enabled

`POST /api/auth/login`

Request body:

```json
{
  "userNameOrEmail": "your-email-or-username",
  "password": "your-password"
}
```

Expected first-step response:

```json
{
  "id": null,
  "accessToken": null,
  "tokenType": null,
  "expiresIn": 60,
  "message": "Two-factor authentication required",
  "status": false,
  "authority": null,
  "twoFactorRequired": true,
  "challengeId": "server-minted-challenge-id"
}
```

At this point no app session is complete yet. Copy `challengeId`; do not set a bearer token for the verify request.

### 5. Verify the TOTP challenge

`POST /api/auth/2fa/verify`

Request body:

```json
{
  "challengeId": "server-minted-challenge-id",
  "code": "123456"
}
```

Field annotations:

- `challengeId`: required, `@NotBlank`, copied from the login response.
- `code`: required, `@NotBlank`, current authenticator code or one unused recovery code.

Expected final response:

```json
{
  "id": "user-id",
  "accessToken": "jwt-access-token",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "message": "You are logged in",
  "status": true,
  "authority": "USER",
  "twoFactorRequired": false,
  "challengeId": null
}
```

### 6. ADD ADMIN RIGHTS TO A USER IN THE DATABASE

Roles are stored in `authority.role` as a PostgreSQL `SMALLINT` (JPA enum ordinal):

| Role        | Value |
|-------------|-------|
| `ADMIN`     | `0`   |
| `USER`      | `1`   |
| `GUEST_USER`| `2`   |

`app_user.authority_id` points at the matching `authority` row. Promote a registered user with one `UPDATE`:

```sql
UPDATE authority a
SET role = 0
FROM app_user u
WHERE u.authority_id = a.id
  AND (u.email = 'your-email@example.com' OR u.username = 'your-username');
```

Replace the email/username placeholders with the account you just set up for 2FA testing. A successful run reports `UPDATE 1`.

#### Option A — psql (Docker)

```bash
docker exec -it db psql -U postgres -d i-love-shopping
```

Paste the `UPDATE` above, then `\q` to exit.

#### Option B — pgAdmin

1. Connect to database `i-love-shopping`.
2. Open **Query Tool**.
3. Paste and execute the same `UPDATE`.

#### Verify

```sql
SELECT u.id, u.username, u.email, a.role
FROM app_user u
JOIN authority a ON a.id = u.authority_id
WHERE u.email = 'your-email@example.com' OR u.username = 'your-username';
```

`role` should be `0` (`ADMIN`).

Log in again (steps 4–5 if 2FA is enabled). The new JWT `authority` claim must be `ADMIN`; an old bearer token still carries the previous role until it expires.


### Add rating to a product in sql

```sql
UPDATE product SET rating_avg = (rating_avg * rating_count + 2) / (rating_count + 1), rating_count = rating_count + 1 WHERE id = 9;
```
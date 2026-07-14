## Testing 2FA With Postman

### 1. Log in normally before 2FA is enabled

`POST /api/auth/login`

Request body:

```json
{
  "userNameOrEmail": "your-email-or-username",
  "password": "your-password",
  "captchaToken": "only-send-when-captcha-is-required"
}
```

Field annotations:

- `userNameOrEmail`: required, `@NotBlank`, size `3..64`.
- `password`: required, `@NotBlank`, size `5..64`.
- `captchaToken`: optional unless the CAPTCHA configuration requires it.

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

- `secret`: Base32 shared secret for manual entry in Google Authenticator or another authenticator app.
- `otpauthUri`: provisioning URI used by QR-code renderers.
- `issuer`: label shown in the authenticator app.

Add the account to the authenticator app using `secret` or `otpauthUri`.

### 3. Confirm TOTP setup

`POST /api/account/2fa/totp/confirm`

Headers:

- `Authorization: Bearer <accessToken>`

Request body:

```json
{
  "code": "123456"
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
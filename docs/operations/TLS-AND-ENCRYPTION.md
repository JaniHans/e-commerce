# TLS and encryption

This document describes transport encryption, encryption at rest, and key handling for the Docker
Compose deployment. Environment-variable values and inline configuration guidance belong in
[`.env.example`](../../.env.example).

## Transport topology

```text
Browser -- HTTPS :443 --> nginx -- HTTP --> backend:8080
Stripe CLI -----------------------------> localhost:8080
```

Nginx is the only TLS terminator. It serves the built frontend and proxies `/api/`, `/oauth2/`, and
`/login/oauth2/` to Spring Boot on the private Compose network. Spring remains HTTP so the same image
works behind nginx or a managed load balancer and the container health check remains simple.

The edge accepts TLS 1.2 and TLS 1.3. Ports 80 and 5173 redirect to HTTPS. PostgreSQL, RabbitMQ,
Mailpit, and backend-to-nginx traffic are not public entry points in this local topology.

Relevant configuration:

- [`frontend/nginx.conf`](../../frontend/nginx.conf)
- [`docker-compose.yml`](../../docker-compose.yml)
- [`backend/src/main/resources/application.properties`](../../backend/src/main/resources/application.properties)

## Local certificate

Create the ignored `certs/` directory and generate a localhost certificate. This Docker-based command
does not require a host OpenSSL installation:

```powershell
New-Item -ItemType Directory -Force certs | Out-Null
docker run --rm -v "${PWD}/certs:/certs" alpine:3.20 sh -c "apk add --no-cache openssl && openssl req -x509 -nodes -days 365 -newkey rsa:2048 -keyout /certs/localhost.key -out /certs/localhost.crt -subj '/CN=localhost' -addext 'subjectAltName=DNS:localhost'"
```

Compose mounts:

- `certs/localhost.crt` as `/etc/nginx/certs/localhost.crt`
- `certs/localhost.key` as `/etc/nginx/certs/localhost.key`

The key and certificate are excluded from Git. Never copy them into the frontend image.

Self-signed certificates encrypt the connection but are not trusted automatically. For local review,
accept the browser warning or import `localhost.crt` into the local trust store. Never use the
self-signed certificate on a public deployment.

## Verification

With the stack running:

```powershell
curl.exe -kI https://localhost
docker compose exec frontend nginx -t
docker compose exec frontend wget -qO- http://backend:8080/actuator/health
```

Optional certificate inspection when OpenSSL is available:

```powershell
openssl s_client -connect localhost:443 -servername localhost
```

Verify that:

- HTTP redirects to `https://localhost`;
- the certificate contains `localhost` in its Subject Alternative Name;
- nginx negotiates TLS 1.2 or TLS 1.3;
- `/api/` requests stay on the same browser origin;
- backend health remains HTTP inside the Compose network.

## HTTPS configuration must change atomically

Changing only one HTTPS-related value can break cookies, OAuth, password reset, or checkout. Keep
these settings aligned using the values documented in `.env.example`:

- frontend API origin;
- credentialed CORS origins;
- refresh, guest-cart, and guest-order Secure cookie flags;
- OAuth success, failure, 2FA, and Google callback URLs;
- password-reset frontend URL;
- Stripe return origin;
- trusted proxy and forwarded-header handling.

Host development uses HTTP values from `frontend/.env.local.example` and
`backend/src/main/resources/application-dev.properties`. Do not combine an HTTPS frontend with an
HTTP API origin.

## Public certificate replacement

A public deployment must use a certificate trusted by browsers, following the
[OWASP Transport Layer Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Protection_Cheat_Sheet.html).
Place the public certificate and private key at the same mounted paths used by nginx, restrict private
key access, and reload nginx after validation. The application images do not change.

Track certificate ownership, issuer, covered hostnames, expiration, renewal method, and rollback
procedure. Test renewal before expiry and never commit private keys.

## Encryption at rest

| Data | Protection | Recoverable |
| --- | --- | --- |
| Password credential | BCrypt | No |
| Refresh token | SHA-256 | No |
| Password-reset token and request fingerprints | SHA-256 | No |
| TOTP recovery codes and login challenges | SHA-256 | No |
| Guest checkout access token | SHA-256 | No |
| TOTP secret | AES-GCM with the dedicated 2FA key | Yes |
| Profile name and address | AES-GCM `v1:` ciphertext | Yes |
| Guest customer identity | AES-GCM `v1:` ciphertext | Yes |
| Order customer and shipping snapshots | AES-GCM `v1:` ciphertext | Yes |
| Stripe provider reference | AES-GCM `v1:` ciphertext | Yes |
| Account email | AES-GCM `v1:` ciphertext + keyed HMAC blind-index | Yes |
| OAuth linking email | AES-GCM `v1:` ciphertext | Yes |

Account email equality and uniqueness queries use a normalized HMAC blind-index. Its key is derived
from `ORDER_DATA_ENCRYPTION_KEY` with an email-specific domain separator, while the recoverable value
uses randomized AES-GCM ciphertext. Flyway V34 adds the lookup column; an idempotent startup backfill
protects legacy account and OAuth email rows.

Payment card number, CVC, and expiry are handled by Stripe Elements and never enter this application.
See [Payments and checkout](PAYMENTS-AND-CHECKOUT.md).

## Key handling

Use independent random 256-bit Base64 keys for JWT signing, TOTP encryption, and order-data
encryption. The environment-variable names and generation hints are documented in `.env.example`.

- Never reuse one key for multiple purposes.
- Never log, commit, email, or place keys in frontend variables.
- Back up encryption keys separately from the database with restricted access.
- Losing an AES key makes its ciphertext unrecoverable.
- Replacing an AES key without a versioned re-encryption migration makes existing rows unreadable.
- Hash-only values cannot be recovered; rotate them by issuing new tokens or credentials.

The `v1:` ciphertext prefix is part of the dual-read migration strategy. Do not bulk-rewrite encrypted
columns without a tested rotation plan and rollback.

## Verification at rest

Run the encryption audit with Docker Engine available for Testcontainers:

```powershell
cd backend
.\mvnw.cmd test "-Dtest=EncryptionAuditTest,ProfileAddressEncryptionIT"
```

The test must inspect native database values and prove that protected fields are ciphertext or hashes,
while entity reads return the expected plaintext. API checks must also prove that provider references,
tokens, secrets, and decrypted fields outside the caller's authorization do not leak.

## Troubleshooting

- **Nginx cannot start:** confirm both certificate files exist and `docker compose exec frontend nginx -t`
  passes.
- **Browser still warns:** the certificate is self-signed or not trusted; verify the SAN and local trust
  store.
- **Cookies disappear:** check the scheme, CORS origin, `Secure` flags, and that requests use the nginx
  origin rather than direct browser calls to port 8080.
- **OAuth redirects to HTTP:** align the application redirects and provider-console callback URL.
- **Existing encrypted rows fail to load:** restore the exact encryption key used to write them; do not
  overwrite the database with a new key.

Further references:

- [Spring Boot forwarded headers](https://docs.spring.io/spring-boot/reference/web/servlet.html#web.servlet.embedded-container)
- [Spring Boot SSL](https://docs.spring.io/spring-boot/reference/howto/webserver.html#howto.webserver.configure-ssl)
- [nginx HTTPS configuration](https://nginx.org/en/docs/http/configuring_https_servers.html)

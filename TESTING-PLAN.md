# TESTING-PLAN — SC-12.0 profile + at-rest PII on `profile`/`address`

Follows [skills/testing/testing.md](skills/testing/testing.md). SC-11.0 crypto tests remain; this branch adds GET/PUT `/api/profile` and encrypts registered-user name/address with the same AES-GCM `UserType`. Stripe HTTP stays mocked.

## Requirements gap (SC-12.0 profile)

Covered by this branch:

- Authenticated `GET/PUT /api/profile` (JWT `sub`): email, first/last name, phone, one saved address; optional password rotation.
- Empty profile returns empty strings (not 404). Duplicate email → 409. Wrong/missing current password → 400. OAuth-only without `PasswordCredential` cannot change email/password.
- Password change: BCrypt hash + `revokeAllForUser`. Passwords and refresh tokens stay hashed, not AES-encrypted.
- `Profile.firstName/lastName`, `Address`, `User.email`, and OAuth link-time email fields use
  `EncryptedStringUserType`. User email equality lookup uses a keyed HMAC blind-index.
- Checkout prefill reads the same Profile/Address rows (plaintext after JPA decrypt).

Not in this branch:

- Username encryption (username remains a non-PII login identifier).
- Multi-address book (`/api/address` remains planned).
- Frontend automated tests (no Vitest in repo).
- TLS / token-bucket rate limiting (Project 3).

## Execution — profile

| Class | What is asserted |
| --- | --- |
| `ProfileServiceTest` | Empty GET; create Profile+Address; postalCode → zipCode; duplicate email; wrong current password; OAuth without credential; password rotate + revoke refresh tokens |
| `ProfileControllerTest` | JWT `sub`; GET empty 200 + `Cache-Control: no-store`; PUT 200; validation 400; duplicate 409; missing JWT → 401 |
| `ProfileAddressEncryptionIT` | `@DataJpaTest` + Testcontainers: native `first_name`/`street` start with `v1:`; entity load is plaintext; `@AfterAll` restores `NoOpFieldEncryptor` |
| `CheckoutServiceTest` | Prefill email-only when profile missing; prefill name/address when rows exist |

## Execution — crypto unit tests (no Spring, unchanged)

| Class | What is asserted |
| --- | --- |
| `AesGcmFieldEncryptorTest` | Round-trip; `v1:` prefix; non-deterministic ciphertext; null; dual-read plaintext without prefix; malformed `v1:` → `IllegalStateException`; wrong key length / invalid Base64 → startup exception **without the key in the message** |
| `EncryptedStringUserTypeTest` | `equals` compares plaintext so two ciphertexts of the same value are not dirty; `nullSafeGet` decrypts; `nullSafeSet` writes `v1:` |
| `EncryptedStringConverterTest` | AES round-trip via converter; `@AfterEach` restores `NoOpFieldEncryptor` so other tests do not leak AES |
| `NoOpFieldEncryptorTest` | Identity fallback |

## Execution — critical flows (existing)

| Area | Classes | What is asserted |
| --- | --- | --- |
| Cart | `CartServiceTest`, `CartControllerTest` | Add/update/remove, guest vs user cart, subtotal, 409 stock conflict, cookie contract |
| Order calculations | `OrderTotalsTest` | Merchandise subtotal + shipping = total |
| Checkout | `CheckoutServiceTest`, `CheckoutControllerTest` | Prefill, pending order + stock hold, Stripe create mocked, 400/409/422/503 ProblemDetail |
| Registration | `AuthServiceTest`, `AuthControllerTest` | Register/login/refresh; no payment or PAN fields |
| Payments | `OrderPaymentSettlementServiceTest`, `StripeWebhookServiceTest`, `PaymentStatusConsumerTest` | Settle paid/failed/cancel; webhook signature + `metadata.orderId`; queue consumer |

## Run

```powershell
cd backend
.\mvnw.cmd test
cd ..\frontend
npm run build
```

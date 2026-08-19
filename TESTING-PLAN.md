# TESTING-PLAN — SC-11.0 at-rest encryption

Follows [skills/testing/testing.md](skills/testing/testing.md): focused unit tests for AES-GCM and Hibernate dirty-check, then existing MockMvc/Mockito coverage for cart, checkout, registration, and payments. Stripe HTTP stays mocked. Do not run Docker Compose, `mvn package`, or a frontend production build.

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-11.0)

Covered by this branch:

- AES-GCM at rest (`ORDER_DATA_ENCRYPTION_KEY`, Base64 256-bit) for order contact details, shipping address snapshots, and `payment.provider_reference`.
- Stored format `v1:` + Base64(IV || ciphertext || tag). Dual-read: values without the prefix stay legacy plaintext; malformed `v1:` blobs fail closed.
- Hibernate `UserType` dirty-checks plaintext so a new IV does not mark unchanged PII dirty on flush.
- API shape unchanged: decrypted shipping address on responses; PaymentIntent id never returned; PAN/CVV never asserted or stored.
- Student can explain how cart, checkout, and payment tests work (see below).

Not in this branch:

- `guest_user` email/name encryption (residual; SC-11.0 list is order details, shipping, payment records).
- Stripe refund on cancel.
- Admin viewing another user's orders.
- Frontend automated tests (no Vitest in repo).
- `InventoryOversellTest` does not persist encrypted entities; it does not `@Import` crypto config.

## Execution — crypto unit tests (no Spring)

| Class | What is asserted |
| --- | --- |
| `AesGcmFieldEncryptorTest` | Round-trip; `v1:` prefix; non-deterministic ciphertext; null; dual-read plaintext without prefix; malformed `v1:` → `IllegalStateException`; wrong key length / invalid Base64 → startup exception **without the key in the message** |
| `EncryptedStringUserTypeTest` | `equals` compares plaintext so two ciphertexts of the same value are not dirty; `nullSafeGet` decrypts; `nullSafeSet` writes `v1:` |
| `EncryptedStringConverterTest` | AES round-trip via converter; `@AfterEach` restores `NoOpFieldEncryptor` so other tests do not leak AES |
| `NoOpFieldEncryptorTest` | Identity encrypt/decrypt still available for tests |

## Execution — critical flows (existing, not rewritten)

These remain the regression gate for cart, checkout, registration, and payment. They are Mockito / standalone MockMvc (or queue unit tests). Stripe is never a live HTTP call.

| Area | Classes | What is asserted |
| --- | --- | --- |
| Cart | `CartServiceTest`, `CartControllerTest` | Add/update/remove, guest vs user cart, subtotal, 409 stock conflict, cookie contract |
| Order calculations | `OrderTotalsTest` | Merchandise subtotal + shipping = total |
| Checkout | `CheckoutServiceTest`, `CheckoutControllerTest` | Prefill, pending order + stock hold, Stripe create mocked, 400/409/422/503 ProblemDetail |
| Registration | `AuthServiceTest`, `AuthControllerTest` | Register/login/refresh; no payment or PAN fields |
| Payments | `OrderPaymentSettlementServiceTest`, `StripeWebhookServiceTest`, `PaymentStatusConsumerTest` | Settle paid/failed/cancel; webhook signature + `metadata.orderId`; queue consumer; PI id compared in Java after decrypt would occur in JPA |

`InventoryOversellTest` (`@DataJpaTest` + Testcontainers) stays stock-only. `application-test.properties` has a fixed all-zero 32-byte test key so a slice that *does* load crypto config can start; this test does not `@Import` `OrderDataEncryptionConfig`.

## Student can explain — cart, checkout, payment

How to demonstrate the tests (artefact for the SC-11.0 “student can explain” item; not frontend Vitest):

1. **Cart** — `CartControllerTest` is standalone MockMvc: HTTP status, JSON, and `Cache-Control: no-store` against a mocked `CartService`. `CartServiceTest` uses Mockito on repositories to pin guest-cookie vs JWT user cart, merge-on-login, and quantity rules. No browser, no Docker.
2. **Checkout** — `CheckoutControllerTest` MockMvc covers GET session and POST pending order (201, validation 400, empty cart, stock 409). `CheckoutServiceTest` mocks Stripe, address validation, and inventory: the service never sees PAN/CVV; the PaymentIntent id is an opaque string. `OrderTotalsTest` is pure arithmetic.
3. **Payment** — `StripeWebhookServiceTest` feeds a mocked Stripe event (no real `sk_`/`whsec` network). Settlement (`OrderPaymentSettlementServiceTest`) asserts status transitions, stock restore, and that `providerReference` is compared in Java (the same value JPA would decrypt). `PaymentStatusConsumerTest` asserts queue handling. **PCI:** tests never assert card number, expiry, or CVC; those fields are absent from DTOs and entities.

Run the same suite the reviewer runs:

```powershell
cd backend
.\mvnw.cmd test
```

## Coverage target

Aim for ~80% on new types: `AesGcmFieldEncryptor`, `EncryptedStringUserType`, `OrderDataEncryptionProperties` (bound in config; constructor-tested via encryptor). Critical flow: persist PII as `v1:` → load plaintext → unchanged flush is not dirty → settlement/email/cancel still see plaintext PI id and email after decrypt.

## Run

```powershell
cd backend
.\mvnw.cmd test
```

Do not run Docker or `npm run build` for this branch.

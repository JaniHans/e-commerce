# TESTING-PLAN-REVIEW — SC-11.0

Reviewed [TESTING-PLAN.md](TESTING-PLAN.md) against [skills/testing/testing.md](skills/testing/testing.md) and the SC-11.0 plan.

## What is solid

- Crypto tests are Spring-free unit tests (same style as `TwoFactorSecretEncryptorTest`): round-trip, IV non-determinism, dual-read, fail-closed `v1:` blobs, key never in exception text.
- Dirty-check is pinned on `EncryptedStringUserType.equals` (plaintext), which is the Hibernate 6/7 failure mode the plan called out.
- Critical flows stay named regression tests (cart, totals, checkout, registration, payments) instead of being rewritten.
- Stripe stays mocked. No Docker / frontend build is required for this gate.
- PCI: plan states there are no PAN/CVV assertions.

## Adjustments applied to TESTING-PLAN.md

- Named `AesGcmFieldEncryptorTest`, `EncryptedStringUserTypeTest`, and `EncryptedStringConverterTest` (AES + `@AfterEach` NoOp restore) instead of a generic “write crypto tests”.
- Added a “Student can explain” section that maps cart / checkout / payment to MockMvc + Mockito (not Vitest).
- Called out `guest_user` plaintext, refunds, and admin cross-user reads as out of scope.
- Documented that `InventoryOversellTest` does not `@Import` crypto config; the test key in `application-test.properties` is only there if a slice needs it.

## Residual risk

- No Testcontainers round-trip that writes a real `order_customer_details` row and asserts ciphertext in SQL. Schema remains Flyway + `ddl-auto=validate`; converter/UserType unit tests cover the mapping contract.
- `@DataJpaTest` will map `EncryptedStringUserType` on entities but will use static `CryptoSupport` NoOp unless the encryptor bean is imported — acceptable because that slice does not persist PII.

No further changes to TESTING-PLAN.md after this review.

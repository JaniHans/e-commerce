# TESTING-PLAN-REVIEW — SC-8.0

Reviewed [TESTING-PLAN.md](TESTING-PLAN.md) against [skills/testing/testing.md](skills/testing/testing.md) and the SC-8.0 checkout plan.

## What is solid

- Integration-first in the style this repo already uses: MockMvc controller tests, then Mockito service tests. No new Testcontainers tax.
- Failed validation is proven **not** to call `OrderRepository.save` (empty cart, Google reject, stock, country allow-list).
- Guest vs logged-in without profile is covered at the service layer (no Profile/address write).
- Google is never called with a real key: mock service + `application-test.properties` `ADDRESS_VALIDATION_ENABLED=false`.
- PCI boundary is tested implicitly: checkout request DTO has no PAN/CVV fields; payment status is `pending`.

## Adjustments applied to TESTING-PLAN.md

- Named the exact test classes instead of a vague “write some tests”.
- Called out the requirements that remain **out of scope** (8.1 email, 9.x Stripe, 10.0 order GET, 11.0 AES) so SC-13.0 is not marked complete for those.
- Documented that frontend Vitest/Playwright is still absent; critical path is backend API.

## Residual risk

- Full `@SpringBootTest` + Flyway V20 against PostgreSQL is not in this suite (same as cart SC-7.0). Schema correctness is verified by `ddl-auto=validate` when the app boots (local/Docker).
- Concurrent oversell is SC-9.1; 8.0 only checks `quantity <= stock_quantity`.

No further changes to TESTING-PLAN.md after this review.

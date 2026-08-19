# TESTING-PLAN-REVIEW — SC-10.0

Reviewed [TESTING-PLAN.md](TESTING-PLAN.md) against [skills/testing/testing.md](skills/testing/testing.md) and the SC-10.0 plan.

## What is solid

- MockMvc covers the HTTP contract: 401, 400 allow-list, 404 IDOR, 409 cancel, `items` vs `content`, `cancellable`.
- Unit tests pin filter/sort/clamp, derived timeline, and the expiry-equivalent cancel path (Stripe retrieve/cancel → settle → cart restore, never inventory restore on the cancellation service).
- Stripe stays mocked. No Docker / frontend build is required for this gate.

## Adjustments applied to TESTING-PLAN.md

- Named `OrderControllerTest`, `OrderQueryServiceTest`, and `OrderCancellationServiceTest` instead of a generic “write order tests”.
- Called out SC-11.0 encryption, refunds, and admin cross-user reads as out of scope.
- Documented that page clamp is asserted in `OrderQueryServiceTest` (controller forwards `size`; service clamps to 50).

## Residual risk

- No new Testcontainers test for `findByUser_Id` EntityGraph pagination. Same gap as other list endpoints; schema remains Flyway + `ddl-auto=validate` at boot.
- Succeeded-PI vs webhook race is covered at the service layer, not with two parallel threads.

No further changes to TESTING-PLAN.md after this review.

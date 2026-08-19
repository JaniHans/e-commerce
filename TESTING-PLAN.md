# TESTING-PLAN — SC-9.1 payments validations

Follows [skills/testing/testing.md](skills/testing/testing.md): API-first MockMvc coverage, then focused Mockito unit tests. Stripe HTTP stays mocked. First Testcontainers PostgreSQL test covers concurrent stock decrement. RabbitMQ Testcontainers is not required; the publisher is mocked or no-op when `app.payments.queue.enabled=false`.

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-9.1)

Covered by this branch:

- Structured logging (`logback-spring.xml`, `X-Correlation-Id`, PCI-safe request summary).
- Stock hold on `placeOrder` (pessimistic lock + guarded UPDATE); restore on first `pending → cancelled`.
- Concurrent oversell prevention (`InventoryOversellTest`, stock=1 → one success, one 409, remaining 0).
- Stripe webhook signature verification; duplicate `event.id` returns 200 without a second publish.
- Decline mapping: `INSUFFICIENT_FUNDS`, `INVALID_CARD`, `EXPIRED_CARD`; Stripe timeout → `GATEWAY_TIMEOUT` 503.
- Payment status queue publisher/consumer/DLQ topology; settlement is idempotent for confirm and consume.
- Success and failed-payment emails (AFTER_COMMIT listeners; `!prod` logs, `prod` SMTP).
- Frontend maps Stripe.js `decline_code` and backend `code` to the same copy.

Not in this branch (later):

- Order list/filter/cancel UI (SC-10.0).
- AES-GCM at rest (SC-11.0).
- Frontend automated tests (not present in the repo yet).

## Execution — unit tests

| Class | What is asserted |
| --- | --- |
| `PaymentDeclineMapperTest` | Stripe decline codes map to stable ProblemDetail codes and user messages |
| `StripeExceptionMapperTest` | `ApiConnectionException` → 503 `GATEWAY_TIMEOUT`; `CardException` → 402 `INSUFFICIENT_FUNDS` |
| `OrderPaymentSettlementServiceTest` | Paid/failed applied once; stock restore and email events only on first transition |
| `InventoryStockServiceTest` | Guarded decrement 0 rows → 409; decrement/restore use sorted product ids |
| `StripeWebhookServiceTest` | Invalid signature rejected; succeeded event published; duplicate event id skips publish |
| `PaymentStatusConsumerTest` | Consumer delegates to settlement |
| `OrderPaymentFailedEmailListenerTest` | Cancelled event sends failed email; paid event does not |
| `CorrelationIdFilterTest` | Header echo, generated id, overlong header rejected |
| `CheckoutServiceTest` | Place order decrements stock; confirm succeeded publishes status; decline with `insufficient_funds` settles failed |
| `StripePaymentClientImplTest` | Euro amounts convert to Stripe minor units |
| `OrderConfirmationEmailServiceProfileTest` | `!prod` logging bean; `prod` SMTP bean |
| `OrderConfirmationEmailListenerTest` | Paid event sends confirmation mail |

## Execution — API (MockMvc)

| Class | What is asserted |
| --- | --- |
| `StripeWebhookControllerTest` | POST webhook 400 without/invalid signature; 200 with signature |
| `CheckoutControllerTest` | Confirm 402 with `INSUFFICIENT_FUNDS`; place order 503 with `GATEWAY_TIMEOUT`; existing 201/409/422 paths |

## Execution — integration

| Class | What is asserted |
| --- | --- |
| `InventoryOversellTest` | Testcontainers PostgreSQL; two parallel decrements with `stock=1`; one success, one `InsufficientStockException`; final `stock_quantity=0` |

`ADDRESS_VALIDATION_ENABLED=false`, Stripe placeholders, and `app.payments.queue.enabled=false` are set in `src/test/resources/application-test.properties`. Rabbit auto-configuration is excluded on the test profile.

## Coverage target

Aim for 80% on checkout/payment/inventory types (`CheckoutService`, `OrderPaymentSettlementService`, `InventoryStockService`, `StripeWebhookService`, decline mapping). Critical user flow “place order, Stripe confirm, webhook/confirm settlement” is covered at service + controller layers.

## Run

```powershell
cd backend
.\mvnw.cmd test
cd ..\frontend
npm run build
```

Docker: `docker compose up --build` must start postgres, rabbitmq, backend, and frontend with Stripe, webhook, RabbitMQ, and logging env vars from `.env.example`.

# Payments and checkout

This document covers the checkout lifecycle, Stripe test payments, webhooks, inventory settlement,
refunds, and payment events. Configuration values and their descriptions remain in
[`.env.example`](../../.env.example) and
[`frontend/.env.local.example`](../../frontend/.env.local.example).

## Architecture

```text
Storefront -> Checkout API -> order + stock hold -> Stripe PaymentIntent
Stripe Elements -> Stripe -> confirm endpoint or signed webhook
Settlement service -> order/payment/inventory state -> RabbitMQ -> email listeners
```

Stripe is the only payment provider. The backend creates and retrieves PaymentIntents; Stripe Elements
collects card details in the browser. The application receives a client secret required by Elements,
but never receives or stores card number, CVC, or expiry.

The payment provider reference is encrypted at rest. It is not part of customer order responses.

## Checkout lifecycle

1. The shopper loads checkout and selects an active shipping method.
2. `POST /api/checkout` validates customer and address data, creates a pending order, reserves stock,
   and creates one card-only Stripe PaymentIntent containing the order id in metadata.
3. The frontend submits Stripe Elements and confirms the payment.
4. `POST /api/checkout/{orderId}/payments/confirm` retrieves the provider state.
5. A signed Stripe webhook independently delivers the authoritative asynchronous state.
6. Both paths use the same settlement service, so order, payment, stock, event, and email transitions
   remain consistent.

Guest checkout uses an HttpOnly random access cookie, not the order id, to authorize confirmation.
Signed-in checkout uses the authenticated account and can prefill the saved profile and address.

## Inventory and payment outcomes

| Outcome | Order/payment behavior | Inventory behavior |
| --- | --- | --- |
| Payment succeeds | Order becomes paid | Existing hold is committed |
| Retryable decline | Order remains pending for another attempt | Hold remains active |
| Payment is cancelled | Order/payment settle as cancelled/failed | Held stock is restored |
| Pending order expires | Worker cancels the PaymentIntent | Held stock is restored |
| Late success after cancellation | Settlement follows the guarded late-success path | Re-hold or compensating refund rules apply |
| Paid order is refunded | Refund state is recorded and event published | Follow the implemented refund stock rule |

Do not change these transitions in documentation. Verify them against
`OrderPaymentSettlementServiceTest`, `PendingOrderExpiryTaskTest`, and
`OrderCancellationServiceTest`.

## Local Stripe setup

Create Stripe test-mode keys and place them in `.env` as described by `.env.example`. The publishable
key is a frontend build argument; secret and webhook keys stay backend-only.

Start the Docker stack, then start webhook forwarding in another terminal:

```powershell
stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe
```

Copy the temporary `whsec_...` value printed by Stripe CLI into the local `.env` webhook-secret entry
and restart the backend. Port 8080 remains published specifically for this host-local callback.
Shoppers still use `https://localhost`.

Use Stripe's current
[test card documentation](https://docs.stripe.com/testing) for success, decline, and additional
authentication scenarios. Test card data belongs in Stripe Elements or test automation only; never
place it in application environment variables, logs, fixtures containing real data, or the database.

For local end-to-end flows, set `CAPTCHA_ENABLED=false`. Keep CAPTCHA enabled in deployed
environments.

## Webhook security and idempotency

Endpoint:

```text
POST /api/payments/webhooks/stripe
```

The controller must pass the unmodified request body and `Stripe-Signature` header to verification.
Missing, malformed, or invalid signatures are rejected. The event id is stored in
`processed_stripe_event`; receiving the same valid event again must not repeat settlement.

The webhook route is excluded from the address-keyed token bucket because provider retries must reach
settlement. This exemption does not bypass signature verification.

Handled payment events include successful, failed, and cancelled PaymentIntents plus supported refund
events. The order id comes from trusted PaymentIntent metadata, not a browser request parameter.

## RabbitMQ and notifications

Successful settlement publishes payment status only after the database transaction commits. Docker
enables the payment queue and declares the exchange, main queues, and dead-letter queues described in
`.env.example`.

Verify RabbitMQ locally at `http://localhost:15672` and email output in Mailpit at
`http://localhost:8025`. Failed messages must retain their dead-letter path rather than being silently
dropped or endlessly requeued.

Expected notifications include order confirmation, terminal payment failure, and refund email where
the implemented transition calls for one.

## Address validation and shipping

Checkout accepts only configured ISO country codes and active shipping methods. Standard and express
amounts seed the database, while runtime checkout reads active `delivery_option` rows.

Google Address Validation is optional locally. When enabled, an unavailable provider fails closed
with HTTP 503 and no order is created. The API key remains backend-only.

## Manual regression

Run these flows against the Docker stack:

1. Guest successful checkout: confirmation is reachable, order is paid, cart result is correct, and
   confirmation email appears.
2. Signed-in successful checkout: profile prefill works and only that user can read the order.
3. Retryable decline: the message is actionable, the order remains pending, and the same order can be
   retried without creating a second stock hold.
4. Additional authentication: return to the HTTPS confirmation route and settle once.
5. Cancellation or expiry: stock is restored and a later duplicate event is harmless.
6. Valid webhook replay: the second delivery is idempotent.
7. Invalid webhook signature: request is rejected without settlement.
8. Admin refund: payment/refund status, inventory rule, RabbitMQ event, and email agree.
9. API and database boundary: no card data or provider reference leaks; stored provider reference
   starts with the expected ciphertext prefix.

## Automated regression

Run the complete backend suite first:

```powershell
cd backend
.\mvnw.cmd clean verify
```

Run the focused group when diagnosing or recording payment-specific evidence:

```powershell
.\mvnw.cmd test "-Dtest=CheckoutServiceTest,CheckoutControllerTest,OrderPaymentSettlementServiceTest,StripeWebhookServiceTest,StripeWebhookControllerTest,StripePaymentClientImplTest,StripeExceptionMapperTest,PaymentDeclineMapperTest,PaymentStatusConsumerTest,PendingOrderExpiryTaskTest,OrderCancellationServiceTest,StripeWebhookRateLimitTest,ComposeHttpsEnvExampleTest,EncryptionAuditTest,OrderPaymentFailedEmailListenerTest"
```

The full suite is the release gate. The focused command is supplementary evidence and must not replace
unrelated regression tests.

## Troubleshooting

- **Webhook stays pending:** verify Stripe CLI is running, forwarding to port 8080, and the current
  webhook secret is loaded by the backend.
- **Guest confirmation is unauthorized:** use the HTTPS storefront origin and check the guest-order
  Secure cookie settings.
- **Payment succeeds but the order does not settle:** inspect webhook signature errors, provider
  metadata, backend logs, and RabbitMQ only after confirming the database transaction.
- **Decline creates multiple orders:** retry payment for the existing pending order; do not restart
  checkout.
- **Stripe is unavailable:** the API should return the mapped gateway error without exposing provider
  internals or losing the stock-hold lifecycle.

# TESTING-PLAN — SC-10.0 order list, detail, cancel

Follows [skills/testing/testing.md](skills/testing/testing.md): API-first MockMvc coverage, then focused Mockito unit tests. Stripe HTTP stays mocked. Do not run Docker Compose, `mvn package`, or a frontend production build.

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-10.0)

Covered by this branch:

- JWT-only order list (`user_id`); guests stay on checkout cookie + confirmation.
- Optional `status` filter and allow-listed `sort` (`date_desc` default) on `customer_order.status` / `created_at` only.
- Page size clamped to 50. Invalid `sort`/`status` → 400.
- Detail GET: wrong owner, guest order, or missing id → 404 (no existence leak).
- Derived `statusUpdates` from `createdAt`/`updatedAt` (no history table); `cancellable` true only for `pending`.
- Cancel pending only. Paid/shipped/delivered/cancelled → 409 `ORDER_NOT_CANCELLABLE`.
- Cancel retrieve/cancel Stripe PI then `settle(CANCELED)` (stock restore inside settlement) and cart restore like expiry. Succeeded PI settles paid and returns 409.
- PCI: `providerReference` / card data not on `OrderResponse`. `paymentClientSecret` omitted on list/detail/cancel.
- Frontend Orders/Detail pages and NavBar/DashBoard links (manual; no Vitest in repo).

Not in this branch:

- AES-GCM at rest (`ORDER_DATA_ENCRYPTION_KEY`) — SC-11.0.
- Stripe refund on cancel.
- Admin viewing another user's orders.
- Frontend automated tests.

## Execution — unit tests

| Class | What is asserted |
| --- | --- |
| `OrderQueryServiceTest` | Status filter uses `findByUser_IdAndStatus`; default sort is `createdAt DESC`; size 200 clamps to 50; pending timeline is one `pending` entry; non-pending adds `{status, updatedAt}` when timestamps differ; `cancellable` matches pending; IDOR/guest → `ResourceNotFoundException` |
| `OrderCancellationServiceTest` | Pending + Stripe cancel + `settle(CANCELED)` + `cartService.restoreOrderItems`; does not call inventory restore directly; succeeded PI → settle paid + 409 and no cart restore; non-pending 409 without Stripe; foreign/guest 404 |

Existing checkout/inventory tests remain the regression gate.

## Execution — API (MockMvc)

| Class | What is asserted |
| --- | --- |
| `OrderControllerTest` | 401 without JWT; list returns `items` (not `content`) and `Cache-Control: no-store`; `status` and `sort=date_desc` forwarded; invalid `sort`/`status` → 400; other user's id → 404; cancel pending → 200 `cancelled` `cancellable=false`; cancel paid → 409 `ORDER_NOT_CANCELLABLE` |

## Coverage target

Aim for ~80% on new types: `OrderQueryService`, `OrderCancellationService`, `OrderController`, `CheckoutOrderMapper.statusUpdates`, `OrderSort`/`OrderStatusFilter`. Critical flow: list own orders → open detail → cancel pending vs 409 on paid.

## Run

```powershell
cd backend
.\mvnw.cmd test
```

Do not run Docker or `npm run build` for this branch.

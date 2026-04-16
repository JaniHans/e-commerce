# System diagram, key design decisions, data flow

## Front end structure

For this project, a domain-first structure is better than a phase-first structure.

Why:

- `1/3`, `2/3`, and `3/3` are delivery phases, not frontend domains.
- React code is easier to maintain when grouped by business area such as `auth`, `catalog`, `cart`, `checkout`, and `admin`.
- This keeps the directory tree beginner-friendly now and still scalable later.

The frontend should stay shallow, route-aware, and feature-oriented.

```text
frontend/
├── src/
│   ├── app/
│   │   ├── App.tsx
│   │   ├── main.tsx
│   │   ├── router/
│   │   ├── providers/
│   │   └── guards/
│   ├── pages/
│   │   ├── HomePage/
│   │   ├── ProductListPage/
│   │   ├── ProductDetailPage/
│   │   ├── SearchResultsPage/
│   │   ├── LoginPage/
│   │   ├── SignupPage/
│   │   ├── CartPage/
│   │   ├── CheckoutPage/
│   │   ├── OrderConfirmationPage/
│   │   ├── AccountPage/
│   │   ├── AdminPage/
│   │   ├── SupportPage/
│   │   ├── AboutPage/
│   │   └── NotFoundPage/
│   ├── features/
│   │   ├── auth/
│   │   │   ├── components/
│   │   │   ├── hooks/
│   │   │   ├── api.ts
│   │   │   ├── types.ts
│   │   │   └── validation.ts
│   │   ├── catalog/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   ├── types.ts
│   │   │   └── utils.ts
│   │   ├── search/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   ├── cart/
│   │   │   ├── components/
│   │   │   ├── hooks/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   ├── checkout/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   ├── types.ts
│   │   │   └── validation.ts
│   │   ├── orders/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   ├── reviews/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   ├── account/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   ├── admin/
│   │   │   ├── components/
│   │   │   ├── api.ts
│   │   │   └── types.ts
│   │   └── support/
│   │       ├── components/
│   │       ├── api.ts
│   │       └── types.ts
│   ├── shared/
│   │   ├── components/
│   │   │   ├── ui/
│   │   │   ├── forms/
│   │   │   ├── navigation/
│   │   │   └── feedback/
│   │   ├── layouts/
│   │   ├── hooks/
│   │   ├── lib/
│   │   ├── types/
│   │   ├── constants/
│   │   └── styles/
│   ├── services/
│   │   └── http/
│   └── assets/
├── public/
└── tests/
    ├── unit/
    ├── integration/
    └── e2e/
```

Why this fits the requirements:

- `1/3` needs `auth`, `catalog`, `search`, login/signup pages, and product pages.
- `2/3` adds `cart`, `checkout`, `orders`, payment-related frontend flows, and account/order pages.
- `3/3` adds `reviews`, `admin`, support pages, and the full customer-facing page set.

Rules:

- `pages/` holds route-level screens only.
- `features/` holds domain logic and domain-specific UI.
- `shared/` holds reusable code that is not tied to one domain.
- `services/http/` holds the base API client and request setup.
- Keep most features flat: `components/`, `api.ts`, `types.ts`, `validation.ts`, `hooks/` is enough for most cases.
- Do not create extra folders until the code volume forces it.

Recommended route groups:

- Public: home, product list, product detail, search, about, support
- Auth: login, signup, password reset, 2FA setup
- Commerce: cart, checkout, order confirmation
- User: account, addresses, order history
- Admin: products, orders, users, reviews, uploads

Practical advice for React + TypeScript + Vite:

- Start with one `frontend/` app, not multiple frontend apps.
- Use route pages for screens and feature folders for real business code.
- Keep DTO-like API response types close to each feature.
- Put only truly reusable components in `shared/components/ui/`.
- Avoid a huge global `components/` folder with mixed concerns.

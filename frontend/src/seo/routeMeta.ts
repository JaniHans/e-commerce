/**
 * Unique per-route title stems and descriptions for the storefront and admin.
 *
 * Titles are stems only; `documentTitle` adds the short brand suffix and length
 * guard. Descriptions are unique copy that `metaDescription` fits to 155–160.
 */

export const ROUTE_META = {
    home: {
        title: "Beeswax candles",
        description:
            "Hand-poured beeswax candles from Naturalmente Amati. Shop pillars and gifts, read reviews, and check out with card-only Stripe payments.",
    },
    login: {
        title: "Log in",
        description:
            "Sign in to Profumo to load your cart, saved address, and order history. Guests can browse candles first, then create an account at checkout if they want.",
    },
    register: {
        title: "Sign up",
        description:
            "Create a Profumo account with email and a password. After you verify, you can save an address, track orders, and leave reviews on candles you purchased.",
    },
    forgotPassword: {
        title: "Reset password",
        description:
            "Request a password reset link for your Profumo account. If the email can be recovered, we send a one-time link. The form never reveals whether an address exists.",
    },
    resetPassword: {
        title: "New password",
        description:
            "Choose a new Profumo password from the emailed reset link. Success does not sign you in automatically, so return to login with the replacement password afterwards.",
    },
    oauthCallback: {
        title: "Google sign-in",
        description:
            "Completing Google sign-in for Profumo. Stay on this page while the shop restores your session from the secure refresh cookie set by the identity callback.",
    },
    twoFactorVerify: {
        title: "Two-step verify",
        description:
            "Enter the authenticator code or a recovery code to finish Profumo sign-in. The page never stores the shared secret and only creates a session after a valid code.",
    },
    twoFactorSetup: {
        title: "Set up 2FA",
        description:
            "Scan the Profumo authenticator QR code, confirm a six-digit code, then save one-time recovery codes. Admin accounts must finish this before using the console.",
    },
    accountSecurity: {
        title: "Account security",
        description:
            "Review two-factor status, enable an authenticator, or regenerate recovery codes. Admin accounts cannot turn 2FA off; shoppers can disable it with a current code.",
    },
    orders: {
        title: "Your orders",
        description:
            "Filter Profumo orders by status, open a confirmation, and cancel a pending order while stock is still held. Signed-in shoppers see only their own history.",
    },
    orderDetail: {
        title: "Order details",
        description:
            "See line items, shipping, estimated delivery, and status history for one Profumo order. Pending orders can still be cancelled before the payment confirms.",
    },
    profile: {
        title: "Edit account",
        description:
            "Update your Profumo name, email, shipping address, and password. Changes apply to future checkouts; past order snapshots stay as they were at purchase time.",
    },
    adminProfile: {
        title: "Admin account",
        description:
            "Read-only admin identity for the Profumo console. Role and two-factor status are shown here; shopper profile fields stay on the customer account screens.",
    },
    cart: {
        title: "Your cart",
        description:
            "Review Profumo cart lines, update quantities, and remove items before checkout. Subtotal updates live. Recommendations sit below the lines when the cart has stock.",
    },
    checkout: {
        title: "Checkout",
        description:
            "Enter contact and shipping, pick a delivery option, and pay with Stripe Payment Element. Card numbers never reach Profumo servers; only card payments are offered.",
    },
    checkoutConfirmation: {
        title: "Order confirmed",
        description:
            "Your Profumo order is confirmed. Check the estimated delivery window, line items, and a link back to orders. Keep this page for your records after Stripe succeeds.",
    },
    market: {
        title: "Market dates",
        description:
            "Find Naturalamente Amati at the next Italian market. Dates, cities, and hours are listed so you can collect beeswax candles in person instead of waiting on delivery.",
    },
    catalog: {
        title: "Shop candles",
        description:
            "Browse Profumo beeswax candles by category, brand, and price. Switch grid or list, sort, and page through the catalog, then open a product for reviews and stock.",
    },
    search: {
        title: "Search results",
        description:
            "Search Profumo candles by name and refine matches with filters, sort, and pagination. Submitting the nav search without a suggestion lands on this results page.",
    },
    dashboard: {
        title: "Account settings",
        description:
            "Open orders, edit your profile, and manage two-factor from the Profumo account hub. Admin sessions also see a console shortcut beside the customer account links.",
    },
    admin: {
        title: "Admin console",
        description:
            "Profumo admin landing for catalog, customer orders, and user roles. Panels link to the management screens. Two-factor enrollment is required before console use.",
    },
    adminOrders: {
        title: "Customer orders",
        description:
            "Search and filter customer orders, open a detail view, and update status or refunds. Admin-only. Shoppers keep using their own order history under the account menu.",
    },
    adminOrderDetail: {
        title: "Customer order",
        description:
            "Inspect one customer order, its timeline, and payment state. Admins can progress status or start a refund without exposing card data or Stripe PaymentIntent ids.",
    },
    adminProducts: {
        title: "Admin products",
        description:
            "Create, edit, and soft-delete catalog products, upload images, and add categories. Bulk JSON import stays on this admin list. Public shoppers never see this screen.",
    },
    adminProductCreate: {
        title: "Create product",
        description:
            "Add a Profumo catalog product with name, price, stock, category, and image. Validation runs before save. The public product page appears after the create succeeds.",
    },
    adminProductEdit: {
        title: "Edit product",
        description:
            "Change a catalog product's details, image, and stock. Soft-delete stays on the list. Public product pages pick up the saved fields on the next shopper request.",
    },
    adminUsers: {
        title: "Admin users",
        description:
            "Search shopper and admin accounts, change roles, and open a user detail. Admin-only. Role changes take effect on the next authenticated request for that user.",
    },
    adminUserDetail: {
        title: "Admin user",
        description:
            "Review one account's role, status, and identity. Admins can adjust access here. Shopper profile fields remain on the customer edit-account page, not this console.",
    },
    contact: {
        title: "Contact us",
        description:
            "Send Naturalamente Amati a message about candles, markets, or an order. The form is protected with CAPTCHA. Success leaves your copy visible so you can confirm it.",
    },
    about: {
        title: "About the house",
        description:
            "Naturalamente Amati pours beeswax candles in Italy. Read the mission, meet the small team, and follow Facebook or Instagram for market dates and new collections.",
    },
    notFound: {
        title: "Page not found",
        description:
            "This Profumo address does not match a shop page. Search the candle catalog or return home. The rest of the storefront routes stay available from the navigation bar.",
    },
    productFallback: {
        title: "Product",
        description:
            "Profumo product details, beeswax candle photographs, stock, reviews, and related pours. Open a product from the catalog or search to see its current price and rating.",
    },
} as const;

export type RouteMetaKey = keyof typeof ROUTE_META;

### FUNCTIONAL REQUIREMENTS

### IMPORTANT
- Load the skills for java-spring-boot.md , java.md and typescript-code-standards.md
- Adhere to security principes found on security.md
- While making an implementation plan for each branch, consider the project as a whole. Scan the requirements at `C:\Users\ThinkpadT580\Desktop\i-love-shopping1\docs\archived\project\PROJECT.md`.
- Each feature will be on that branch name found in the chapter title.
- Avoid hardcoded property values , mark them in the .env.example and add @configuration java files for new properties or api key values
- Commit and push only to the target branch after testing is done and the entire project builds.
- Update the `.env.example`, and for frontend also `env.local`; for backend only runs, update backend env examples.
- Update Docker files accordingly to support a full build from Docker which also needs to build without errors. Otherwise repeat the cycle of tasks required in the branch.
- Update README for any additional `.env.example` values; explain those values and how to set them up in an external environment if needed, describing with links or setup like we did for reCAPTCHA or Google OAuth.
-Payments and card details handling is a very highly sensitive matter. Comply to PCI DSS principles
- Update `openapi.yml` each time endpoints are used.
- Ask permission if you change anything in the security config or database design.
- **Each time a branch is done:** check that branch section for **WHAT** is done, and mark items like this:
  - `[x]` — done
  - `[?]` — unclear / needs verification
  - `[]` — not done yet

### Features - PR names

## feature/db-design-cart/SC-7.0

- [x] The database schema includes tables and relationships to support the shopping cart functionality, including guest carts and persistent carts for logged-in users.
- [x] The shopping cart displays product information for each item, including name, price, and a thumbnail image.
- [x] Users can add, remove, and update quantities of items in the cart with real-time total calculations.
- [x] A guest cart is implemented for non-registered users, saving their selections temporarily.
- [x] A persistent cart is implemented for logged-in users, retaining items across sessions.
- [x] - Add to Cart button should be on the products browsing page under each product card  below the price
- [x] apply ## feature/testing/SC-13.0

## feature/checkout/SC-8.0

- [x] The system handles out-of-stock scenarios gracefully when users attempt to add items to the cart.
- [x] The system implements a single-page checkout process.
- [x] The checkout page collects basic information, address input, and payment selection.
- [x] For logged-in users, known information is pre-filled in the checkout form.
- [x] The system validates entered shipping address for accuracy.
- [x] An order summary is provided during checkout, displaying all items, quantities, and costs.
- [x] apply ## feature/testing/SC-13.0


## feature/payments-infrastructure/SC-9.0

- [x] The payment system integrates with Stripe simulation sandbox APIs.
- [x] The payment form uses the payment provider's secure form elements instead of handling card details directly.
- [x] The card validation system checks number format, expiry date, and CVV before form submission.
- [x] Student can explain the concept of PCI DSS compliance and why sensitive payment data should not be stored on application servers.
- [x] The system sends an email confirmation to the user after a successful order placement.
- [x] The checkout process handles and displays appropriate error messages for invalid inputs or failed transactions.
- [x] Verify specific error messages for: missing required fields, invalid formats (email, phone, address), payment validation, and network errors.
- [x] apply ## feature/testing/SC-13.0

## feature/payments-validations/SC-9.1

- [x] internal logging for entire project critical actions,
- [x] logging for running the application so we can quickly decipher through logs what is wrong if runtime something is failing
- [x] The order system updates status appropriately upon receiving callbacks from payment provider (successful or failed payments).
- [x] The payment system publishes status updates to a message queue.
- [x] The notification system sends appropriate emails for both successful and failed payment scenarios.
- [x] The payment system responds to specific failure scenarios.
- [x] System must handle: insufficient funds error, invalid card number error, expired card error, and payment gateway timeout.
- [x] The inventory system prevents overselling during concurrent payments.
- [x] Multiple simultaneous payments for the same product should not result in overselling inventory.
- [x] apply ## feature/testing/SC-13.0

## feature/order-filtering/SC-10.0

- [x] The order filtering system allows users to sort by date and order status.
- [x] The order details page displays full order information including status updates.
- [x] The order cancellation system allows cancellations for unprocessed orders.
- [x] The inventory system updates stock levels when orders are placed or cancelled.
- [x] All sensitive data stored in database is encrypted at rest for order and payment data.
- [x] apply ## feature/testing/SC-13.0

## feature/security-payments-orders/SC-11.0

- [x] Check encryption implementation for: order details, shipping addresses, and payment transaction records.
- [x] Student can explain their approach to testing cart functionality, checkout flows, and payment integration.
- [x] apply ## feature/testing/SC-13.0

## feature/testing/SC-13.0

Ask the student to explain and demonstrate the functionality of the tests.

Automated tests exist for:

- Unit tests (cart functionality, order calculations)
- Critical User Flow tests (registration, checkout process)

## feature/extras/SC-12.0
- [x] Ensure the quality of the following , no bugs , errors and logical holes
- [x] Shopping cart implementation quality, user experience, and data persistence across guest/logged-in scenarios.
- [x] Checkout process flow, error handling, and user guidance throughout the payment journey.
- [x] Payment integration security, transaction handling, and proper response to various payment scenarios.
- [x] Order management functionality, status tracking, and message queue implementation.
- [x] Project application is containerized using Docker.
- [x] The project uses Docker to containerize the application and its dependencies. Host prerequisites are limited to Docker and payment simulation CLI — all other dependencies are managed within containers.
- [x] Signed-in customers can fill missing profile name, email, password, and one saved address (`GET/PUT /api/profile`, `/account/profile`); checkout prefill uses those rows.
- [x] Registered-user `profile` / `address` PII is encrypted at rest with the same AES-GCM `UserType` as order snapshots (`ORDER_DATA_ENCRYPTION_KEY`). Passwords and session tokens stay hashed.

## feature/docs/SC-14.0

- [] The README file contains updated project overview, entity relationship diagram, setup instructions, and usage guide for the commerce functionality.

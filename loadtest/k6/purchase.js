/**
 * Purchase scenario — browser-based checkout through the Stripe Payment Element.
 *
 * Uses k6/browser to drive the real frontend UI: register, browse to a product,
 * add to cart, fill checkout, complete Stripe payment, and verify confirmation.
 *
 * Stripe sandbox rate limits are lower than browse, so this scenario runs at a
 * reduced VU count. Each iteration creates one paid order.
 */
import { browser } from "k6/browser";
import { check, sleep } from "k6";
import { Counter } from "k6/metrics";

const FRONTEND_URL = __ENV.FRONTEND_URL || "https://frontend";
const PURCHASE_COMPLETED = new Counter("purchase_completed");
const PURCHASE_ERRORS = new Counter("purchase_errors");

export default async function purchase() {
    const page = await browser.newPage({
        ignoreHTTPSErrors: true,
    });

    try {
        const vu = __VU;
        const iter = __ITER;
        const email = `k6-buyer-${vu}-${iter}@example.test`;
        const password = "LoadTest123!";

        // 1. Register
        await page.goto(`${FRONTEND_URL}/register`, { waitUntil: "networkidle" });
        await page.locator('input[type="email"]').fill(email);
        const passwordFields = page.locator('input[type="password"]');
        await passwordFields.first().fill(password);
        // Some forms have a confirm password field
        if ((await passwordFields.count()) > 1) {
            await passwordFields.nth(1).fill(password);
        }
        await page.locator('button[type="submit"]').click();
        await page.waitForNavigation({ waitUntil: "networkidle", timeout: 15000 }).catch(() => {});
        sleep(1);

        // 2. Login (if registration redirected to login or stayed)
        const url = page.url();
        if (url.includes("/login") || url.includes("/register")) {
            await page.goto(`${FRONTEND_URL}/login`, { waitUntil: "networkidle" });
            await page.locator('input[name="userNameOrEmail"], input[type="email"]').first().fill(email);
            await page.locator('input[type="password"]').first().fill(password);
            await page.locator('button[type="submit"]').click();
            await page.waitForNavigation({ waitUntil: "networkidle", timeout: 15000 }).catch(() => {});
            sleep(1);
        }

        // 3. Browse to a product
        await page.goto(`${FRONTEND_URL}/product`, { waitUntil: "networkidle" });
        sleep(0.5);

        // Click the first product link
        const productLink = page.locator('a[href*="/product/"]').first();
        if (productLink) {
            await productLink.click();
            await page.waitForNavigation({ waitUntil: "networkidle", timeout: 10000 }).catch(() => {});
        }
        sleep(0.5);

        // 4. Add to cart
        const addBtn = page.locator('button:has-text("Add to cart"), button:has-text("Add to Cart")').first();
        if (addBtn) {
            await addBtn.click();
            sleep(1);
        }

        // 5. Go to checkout
        await page.goto(`${FRONTEND_URL}/checkout`, { waitUntil: "networkidle" });
        sleep(1);

        // 6. Fill checkout form fields
        await fillIfEmpty(page, 'input[autocomplete="email"]', email);
        await fillIfEmpty(page, 'input[autocomplete="given-name"]', "Load");
        await fillIfEmpty(page, 'input[autocomplete="family-name"]', "Tester");
        await fillIfEmpty(page, 'input[autocomplete="tel"]', "+37255512345");
        await fillIfEmpty(page, 'input[autocomplete="street-address"]', "Test Street 1");
        await fillIfEmpty(page, 'input[autocomplete="address-level2"]', "Tallinn");
        await fillIfEmpty(page, 'input[autocomplete="postal-code"]', "10111");

        // Select country if a select exists
        const countrySelect = page.locator('select[name="country"], select[autocomplete="country"]').first();
        if (countrySelect) {
            try {
                await countrySelect.selectOption("EE");
            } catch (_) {
                // may not be a select
            }
        }
        sleep(1);

        // 7. Fill Stripe Payment Element (card number in iframe)
        // Stripe Payment Element renders in an iframe. We use the Stripe test card.
        try {
            const stripeFrame = page.locator('iframe[name*="__privateStripeFrame"]').first();
            if (stripeFrame) {
                const frame = await stripeFrame.contentFrame();
                if (frame) {
                    const cardNumber = frame.locator('input[name="number"]').first();
                    if (cardNumber) {
                        await cardNumber.fill("4242424242424242");
                    }
                    const cardExpiry = frame.locator('input[name="expiry"]').first();
                    if (cardExpiry) {
                        await cardExpiry.fill("12 / 30");
                    }
                    const cardCvc = frame.locator('input[name="cvc"]').first();
                    if (cardCvc) {
                        await cardCvc.fill("123");
                    }
                }
            }
        } catch (e) {
            console.log(`Stripe iframe fill failed: ${e.message}`);
        }
        sleep(1);

        // 8. Submit checkout
        const payBtn = page.locator('button[type="submit"]:has-text("Pay"), button[type="submit"]').first();
        if (payBtn) {
            await payBtn.click();
        }

        // 9. Wait for confirmation page
        try {
            await page.waitForNavigation({ waitUntil: "networkidle", timeout: 30000 });
        } catch (_) {
            // timeout — check if we're on confirmation anyway
        }
        sleep(2);

        const finalUrl = page.url();
        const bodyText = await page.locator("body").textContent().catch(() => "");
        const confirmed =
            finalUrl.includes("/checkout/confirmation") ||
            bodyText.includes("Order confirmed") ||
            bodyText.includes("Order reference");

        check(null, { "purchase confirmed": () => confirmed });
        if (confirmed) {
            PURCHASE_COMPLETED.add(1);
        } else {
            PURCHASE_ERRORS.add(1);
        }
    } catch (e) {
        console.log(`Purchase scenario error: ${e.message}`);
        PURCHASE_ERRORS.add(1);
    } finally {
        await page.close();
    }
}

async function fillIfEmpty(page, selector, value) {
    try {
        const el = page.locator(selector).first();
        if (el) {
            const current = await el.inputValue().catch(() => "");
            if (!current || current.trim() === "") {
                await el.fill(value);
            }
        }
    } catch (_) {
        // field may not exist on this page layout
    }
}

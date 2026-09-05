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
    let step = "open registration";

    try {
        const vu = __VU;
        const iter = __ITER;
        const email = `k6-buyer-${vu}-${iter}@example.test`;
        const password = "LoadTest123!";

        // 1. Register
        step = "register";
        await page.goto(`${FRONTEND_URL}/register`, { waitUntil: "networkidle" });
        await page.locator('input[type="email"]').fill(email);
        const passwordFields = page.locator('input[type="password"]');
        await passwordFields.first().fill(password);
        // Some forms have a confirm password field
        if ((await passwordFields.count()) > 1) {
            await passwordFields.nth(1).fill(password);
        }
        await page.locator('button[type="submit"]').click();
        sleep(2);

        // 2. Login (if registration redirected to login or stayed)
        step = "login";
        const url = page.url();
        if (url.includes("/login") || url.includes("/register")) {
            await page.goto(`${FRONTEND_URL}/login`, { waitUntil: "networkidle" });
            await page.locator('input[name="userNameOrEmail"], input[type="email"]').first().fill(email);
            await page.locator('input[type="password"]').first().fill(password);
            await page.locator('button[type="submit"]').click();
            sleep(2);
        }

        // 3. Browse to a product
        step = "open product";
        await page.goto(`${FRONTEND_URL}/product`, { waitUntil: "networkidle" });
        sleep(0.5);

        // Click the first product link
        const productLink = page.locator('a[href*="/product/"]').first();
        if ((await productLink.count()) === 0) {
            throw new Error("No product link found");
        }
        await productLink.click();
        sleep(0.5);

        // 4. Add to cart
        step = "add product to cart";
        const addBtn = page.locator('[data-testid="add-to-cart"]').first();
        if ((await addBtn.count()) === 0) {
            throw new Error("No enabled add-to-cart button found");
        }
        await addBtn.click();
        sleep(1);

        // 5. Go to checkout
        step = "open checkout";
        await page.goto(`${FRONTEND_URL}/checkout`, { waitUntil: "networkidle" });
        sleep(1);

        // 6. Fill checkout form fields
        step = "fill checkout";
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
        step = "fill Stripe payment element";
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
        step = "submit checkout";
        const payBtn = page.locator('[data-testid="checkout-submit"]').first();
        if ((await payBtn.count()) === 0) {
            throw new Error("No checkout submit button found");
        }
        await payBtn.click();

        // 9. Wait for confirmation page
        step = "wait for confirmation";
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
            return true;
        } else {
            PURCHASE_ERRORS.add(1);
            return false;
        }
    } catch (e) {
        const detail = e && typeof e === "object" && "message" in e ? e.message : String(e);
        console.log(`Purchase scenario failed at "${step}": ${detail}`);
        PURCHASE_ERRORS.add(1);
        return false;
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

/**
 * Client-side syntactic checks for the checkout form.
 * Server and Google Address Validation remain the source of truth.
 */
export type CheckoutFormValues = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    street: string;
    city: string;
    state: string;
    postalCode: string;
    country: string;
    shippingMethod: string;
    paymentMethod: string;
};

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^[+0-9][0-9\s().-]{6,31}$/;

/**
 * @param values current form
 * @returns field-name to message map; empty when the contact/shipping form looks complete
 */
export function validateCheckoutForm(values: CheckoutFormValues): Record<string, string> {
    const errors: Record<string, string> = {};
    const email = values.email.trim();
    if (!email) {
        errors.email = "Email is required";
    } else if (!EMAIL_PATTERN.test(email)) {
        errors.email = "Enter a valid email address";
    }
    if (!values.firstName.trim()) {
        errors.firstName = "First name is required";
    }
    if (!values.lastName.trim()) {
        errors.lastName = "Last name is required";
    }
    const phone = values.phone.trim();
    if (!phone) {
        errors.phone = "Phone number is required";
    } else if (!PHONE_PATTERN.test(phone)) {
        errors.phone = "Enter a valid phone number";
    }
    if (!values.street.trim()) {
        errors.street = "Street is required";
    }
    if (!values.city.trim()) {
        errors.city = "City is required";
    }
    if (!values.postalCode.trim()) {
        errors.postalCode = "Postal code is required";
    }
    if (!values.country.trim() || values.country.trim().length !== 2) {
        errors.country = "Select a shipping country";
    }
    if (values.shippingMethod !== "standard" && values.shippingMethod !== "express") {
        errors.shippingMethod = "Select a shipping method";
    }
    if (values.paymentMethod !== "card") {
        errors.paymentMethod = "Select card payment";
    }
    return errors;
}

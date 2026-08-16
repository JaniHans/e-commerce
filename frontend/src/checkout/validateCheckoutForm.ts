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

/**
 * @param values current form
 * @returns error message, or null when the form looks complete
 */
export function validateCheckoutForm(values: CheckoutFormValues): string | null {
    if (!values.email.trim() || values.email.trim().length < 7) {
        return "Provide a valid email before placing the order";
    }
    if (!values.firstName.trim() || !values.lastName.trim()) {
        return "First name and last name are required";
    }
    if (!values.phone.trim()) {
        return "Phone number is required";
    }
    if (!values.street.trim() || !values.city.trim() || !values.postalCode.trim()) {
        return "Street, city, and postal code are required";
    }
    if (!values.country.trim() || values.country.trim().length !== 2) {
        return "Select a shipping country";
    }
    if (values.shippingMethod !== "standard" && values.shippingMethod !== "express") {
        return "Select a shipping method";
    }
    if (values.paymentMethod !== "card" && values.paymentMethod !== "paypal" && values.paymentMethod !== "manual") {
        return "Select a payment method";
    }
    return null;
}

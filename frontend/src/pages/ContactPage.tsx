/**
 * Public contact form. CAPTCHA action is `contact`. Success leaves fields filled.
 */
import { useState, type FormEvent } from "react";
import NavBar from "../components/NavBar.tsx";
import Footer from "../components/Footer.tsx";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";
import { contactApi } from "../contact/api.ts";
import type { ContactFieldErrors, ContactRequest } from "../contact/types.ts";
import { captchaProvider } from "../security/captcha/provider.ts";

const EMPTY_FIELDS: ContactRequest = {
    name: "",
    email: "",
    subject: "",
    message: "",
};

/**
 * Renders the storefront contact form with inline validation and a persistent success state.
 */
function ContactPage() {
    const [fields, setFields] = useState<ContactRequest>(EMPTY_FIELDS);
    const [fieldErrors, setFieldErrors] = useState<ContactFieldErrors>({});
    const [formError, setFormError] = useState("");
    const [sent, setSent] = useState(false);
    const [isLoading, setIsLoading] = useState(false);

    async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
        event.preventDefault();
        setFormError("");
        setFieldErrors({});
        setSent(false);
        setIsLoading(true);

        let captchaToken: string | undefined;
        try {
            captchaToken = await captchaProvider.execute("contact");
        } catch {
            setIsLoading(false);
            setFormError("CAPTCHA verification could not be started. Try again.");
            return;
        }

        const result = await contactApi.submit({ ...fields, captchaToken });
        setIsLoading(false);
        if (result.kind === "error") {
            setFieldErrors({
                name: result.errors?.name,
                email: result.errors?.email,
                subject: result.errors?.subject,
                message: result.errors?.message,
            });
            setFormError(result.message);
            return;
        }
        setSent(true);
    }

    function updateField(key: keyof Omit<ContactRequest, "captchaToken">, value: string): void {
        setFields((current) => ({ ...current, [key]: value }));
    }

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.contact.title} description={ROUTE_META.contact.description} />
            <NavBar />
            <main className="mx-auto max-w-2xl px-4 py-12 sm:px-6 lg:px-8">
                <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">Support</p>
                <h1 className="mt-2 text-3xl font-semibold text-stone-950">Contact us</h1>
                <p className="mt-3 text-sm leading-6 text-stone-600">
                    Questions about candles, markets, or an order? Send a message. We read every note.
                </p>

                <form onSubmit={handleSubmit} className="mt-8 space-y-5" noValidate>
                    <Field
                        id="contact-name"
                        label="Name"
                        value={fields.name}
                        error={fieldErrors.name}
                        onChange={(value) => updateField("name", value)}
                        autoComplete="name"
                    />
                    <Field
                        id="contact-email"
                        label="Email"
                        type="email"
                        value={fields.email}
                        error={fieldErrors.email}
                        onChange={(value) => updateField("email", value)}
                        autoComplete="email"
                    />
                    <Field
                        id="contact-subject"
                        label="Subject"
                        value={fields.subject}
                        error={fieldErrors.subject}
                        onChange={(value) => updateField("subject", value)}
                    />
                    <div>
                        <label htmlFor="contact-message" className="block text-sm font-semibold text-stone-800">
                            Message
                        </label>
                        <textarea
                            id="contact-message"
                            name="message"
                            rows={6}
                            value={fields.message}
                            onChange={(event) => updateField("message", event.target.value)}
                            aria-invalid={Boolean(fieldErrors.message)}
                            aria-describedby={fieldErrors.message ? "contact-message-error" : undefined}
                            className="mt-2 block w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                        />
                        {fieldErrors.message && (
                            <p id="contact-message-error" className="mt-1 text-sm text-red-600">
                                {fieldErrors.message}
                            </p>
                        )}
                    </div>
                    <button
                        type="submit"
                        disabled={isLoading}
                        className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:bg-stone-400"
                    >
                        {isLoading ? "Sending…" : "Send message"}
                    </button>
                </form>

                {sent && (
                    <p className="mt-6 rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800" role="status">
                        Thank you. We received your message and left your text in place so you can review it.
                    </p>
                )}
                {formError && !sent && (
                    <p className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">
                        {formError}
                    </p>
                )}
            </main>
            <Footer />
        </div>
    );
}

type FieldProps = {
    id: string;
    label: string;
    value: string;
    error?: string;
    type?: string;
    autoComplete?: string;
    onChange: (value: string) => void;
};

/**
 * Labeled text input with an inline error.
 */
function Field({ id, label, value, error, type = "text", autoComplete, onChange }: FieldProps) {
    return (
        <div>
            <label htmlFor={id} className="block text-sm font-semibold text-stone-800">
                {label}
            </label>
            <input
                id={id}
                name={id}
                type={type}
                value={value}
                autoComplete={autoComplete}
                onChange={(event) => onChange(event.target.value)}
                aria-invalid={Boolean(error)}
                aria-describedby={error ? `${id}-error` : undefined}
                className="mt-2 block w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
            />
            {error && (
                <p id={`${id}-error`} className="mt-1 text-sm text-red-600">
                    {error}
                </p>
            )}
        </div>
    );
}

export default ContactPage;

/**
 * Authenticated account profile: name, email, password, and one saved address.
 *
 * GET /profile fills the form (empty strings mean unfilled since registration).
 * PUT replaces those fields. A password change revokes refresh tokens, so the
 * page logs out and sends the shopper to /login.
 */
import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Link, Navigate, useNavigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { authApi } from "../../auth/api.ts";
import { greetingFirstName } from "../../auth/greetingName.ts";
import { useAuth } from "../../context/useAuth.ts";
import { profileApi } from "../../profile/api.ts";
import {
    isProfileError,
    PROFILE_COUNTRIES,
    type Profile,
    type ProfileUpdateRequest,
} from "../../profile/types.ts";

const ADMIN_AUTHORITY = "ADMIN";
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^[+0-9][0-9\s().-]{6,31}$/;
const MIN_PASSWORD_LENGTH = 5;
const MAX_PASSWORD_LENGTH = 64;
const DEFAULT_COUNTRY = PROFILE_COUNTRIES[0];

type ProfileFormValues = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    street: string;
    city: string;
    state: string;
    postalCode: string;
    country: string;
    currentPassword: string;
    newPassword: string;
};

const EMPTY_FORM: ProfileFormValues = {
    email: "",
    firstName: "",
    lastName: "",
    phone: "",
    street: "",
    city: "",
    state: "",
    postalCode: "",
    country: DEFAULT_COUNTRY,
    currentPassword: "",
    newPassword: "",
};

function FieldError({ message }: { message?: string }): ReactNode {
    if (!message) {
        return null;
    }
    return <p className="mt-1 text-xs text-red-700">{message}</p>;
}

function profileToForm(profile: Profile): ProfileFormValues {
    const country = profile.address.country.trim().toUpperCase();
    return {
        email: profile.email,
        firstName: profile.firstName,
        lastName: profile.lastName,
        phone: profile.phone,
        street: profile.address.street,
        city: profile.address.city,
        state: profile.address.state ?? "",
        postalCode: profile.address.postalCode,
        country: country || DEFAULT_COUNTRY,
        currentPassword: "",
        newPassword: "",
    };
}

function emailChanged(formEmail: string, originalEmail: string): boolean {
    return formEmail.trim().toLowerCase() !== originalEmail.trim().toLowerCase();
}

/**
 * Client-side syntactic checks. The server remains the source of truth.
 *
 * @param values - Current form
 * @param originalEmail - Email loaded from GET (used to require current password)
 * @returns field-name to message map; empty when the form looks complete
 */
function validateProfileForm(
    values: ProfileFormValues,
    originalEmail: string,
): Record<string, string> {
    const errors: Record<string, string> = {};
    const email = values.email.trim();
    if (!email) {
        errors.email = "Email is required";
    } else if (email.length < 7 || email.length > 64 || !EMAIL_PATTERN.test(email)) {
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
        errors.country = "Select a country";
    }
    const newPassword = values.newPassword.trim();
    if (newPassword.length > 0) {
        if (newPassword.length < MIN_PASSWORD_LENGTH || newPassword.length > MAX_PASSWORD_LENGTH) {
            errors.newPassword = "New password must be between 5 and 64 characters";
        }
    }
    if (emailChanged(values.email, originalEmail) || newPassword.length > 0) {
        if (!values.currentPassword) {
            errors.currentPassword = "Current password is required to change email or password";
        }
    }
    return errors;
}

function toUpdateRequest(values: ProfileFormValues, originalEmail: string): ProfileUpdateRequest {
    const newPassword = values.newPassword.trim();
    const request: ProfileUpdateRequest = {
        email: values.email.trim(),
        firstName: values.firstName.trim(),
        lastName: values.lastName.trim(),
        phone: values.phone.trim(),
        address: {
            street: values.street.trim(),
            city: values.city.trim(),
            state: values.state.trim(),
            postalCode: values.postalCode.trim(),
            country: values.country.trim().toUpperCase(),
        },
    };
    if (emailChanged(values.email, originalEmail) || newPassword.length > 0) {
        request.currentPassword = values.currentPassword;
    }
    if (newPassword.length > 0) {
        request.newPassword = newPassword;
    }
    return request;
}

function mapProfileFieldErrors(errors: Record<string, string> | undefined): Record<string, string> {
    if (!errors) {
        return {};
    }
    const mapped: Record<string, string> = { ...errors };
    const aliases: Array<[string, string]> = [
        ["address.street", "street"],
        ["address.city", "city"],
        ["address.state", "state"],
        ["address.postalCode", "postalCode"],
        ["address.country", "country"],
    ];
    for (const [from, to] of aliases) {
        if (mapped[from] && !mapped[to]) {
            mapped[to] = mapped[from];
        }
    }
    return mapped;
}

/**
 * Renders the signed-in user's editable profile form.
 */
function ProfilePage() {
    const { authenticatedSession, login, logout } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";
    const navigate = useNavigate();
    const isAdmin = authenticatedSession?.authority === ADMIN_AUTHORITY;

    const [form, setForm] = useState<ProfileFormValues>(EMPTY_FORM);
    const [originalEmail, setOriginalEmail] = useState("");
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

    useEffect(() => {
        if (isAdmin || !accessToken) {
            return;
        }
        let cancelled = false;

        async function loadProfile(): Promise<void> {
            const result = await profileApi.getProfile(accessToken);
            if (cancelled) {
                return;
            }
            if (isProfileError(result)) {
                setError(result.message);
            } else {
                setForm(profileToForm(result));
                setOriginalEmail(result.email);
            }
            setLoading(false);
        }

        void loadProfile();
        return () => {
            cancelled = true;
        };
    }, [accessToken, isAdmin]);

    function update(field: keyof ProfileFormValues, value: string): void {
        setForm((current) => ({ ...current, [field]: value }));
    }

    async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
        event.preventDefault();
        if (!accessToken || saving) {
            return;
        }
        const nextErrors = validateProfileForm(form, originalEmail);
        setFieldErrors(nextErrors);
        setSuccess(null);
        if (Object.keys(nextErrors).length > 0) {
            setError("Please correct the highlighted fields.");
            return;
        }
        setSaving(true);
        setError(null);
        const result = await profileApi.updateProfile(accessToken, toUpdateRequest(form, originalEmail));
        setSaving(false);
        if (isProfileError(result)) {
            setFieldErrors(mapProfileFieldErrors(result.errors));
            setError(result.message);
            return;
        }
        if (result.passwordChanged) {
            await authApi.logout();
            logout();
            navigate("/login");
            return;
        }
        setForm(profileToForm(result));
        setOriginalEmail(result.email);
        setSuccess("Account details saved.");
        if (authenticatedSession) {
            login({
                ...authenticatedSession,
                displayName: greetingFirstName(result.firstName),
            });
        }
    }

    if (isAdmin) {
        return <Navigate to="/account/admin-profile" replace />;
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.profile.title} description={ROUTE_META.profile.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <header className="mb-8">
                    <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                        Account
                    </p>
                    <h1 className="mt-1 text-3xl font-semibold text-stone-950">Edit account</h1>
                    <p className="mt-2 max-w-2xl text-sm text-stone-600">
                        Update your name, email, phone, and saved shipping address. Changing email or
                        password requires your current password.
                    </p>
                    <Link
                        to="/my-account"
                        className="mt-3 inline-block text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                    >
                        Back to account
                    </Link>
                </header>

                {loading && (
                    <p className="text-sm text-stone-600">Loading…</p>
                )}

                {error && (
                    <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {success && (
                    <div className="mb-4 rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
                        {success}
                    </div>
                )}

                {!loading && (
                    <form onSubmit={handleSubmit} className="space-y-6">
                        <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                            <h2 className="text-lg font-semibold text-stone-950">Contact</h2>
                            <div className="mt-4 grid gap-4 sm:grid-cols-2">
                                <label className="text-sm sm:col-span-2">
                                    Email
                                    <input
                                        type="email"
                                        value={form.email}
                                        onChange={(event) => update("email", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="email"
                                    />
                                    <FieldError message={fieldErrors.email} />
                                </label>
                                <label className="text-sm">
                                    First name
                                    <input
                                        value={form.firstName}
                                        onChange={(event) => update("firstName", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="given-name"
                                    />
                                    <FieldError message={fieldErrors.firstName} />
                                </label>
                                <label className="text-sm">
                                    Last name
                                    <input
                                        value={form.lastName}
                                        onChange={(event) => update("lastName", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="family-name"
                                    />
                                    <FieldError message={fieldErrors.lastName} />
                                </label>
                                <label className="text-sm sm:col-span-2">
                                    Phone
                                    <input
                                        value={form.phone}
                                        onChange={(event) => update("phone", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="tel"
                                    />
                                    <FieldError message={fieldErrors.phone} />
                                </label>
                            </div>
                        </section>

                        <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                            <h2 className="text-lg font-semibold text-stone-950">Shipping address</h2>
                            <div className="mt-4 grid gap-4 sm:grid-cols-2">
                                <label className="text-sm sm:col-span-2">
                                    Street
                                    <input
                                        value={form.street}
                                        onChange={(event) => update("street", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="street-address"
                                    />
                                    <FieldError message={fieldErrors.street} />
                                </label>
                                <label className="text-sm">
                                    City
                                    <input
                                        value={form.city}
                                        onChange={(event) => update("city", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="address-level2"
                                    />
                                    <FieldError message={fieldErrors.city} />
                                </label>
                                <label className="text-sm">
                                    State / region
                                    <input
                                        value={form.state}
                                        onChange={(event) => update("state", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="address-level1"
                                    />
                                    <FieldError message={fieldErrors.state} />
                                </label>
                                <label className="text-sm">
                                    Postal code
                                    <input
                                        value={form.postalCode}
                                        onChange={(event) => update("postalCode", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="postal-code"
                                    />
                                    <FieldError message={fieldErrors.postalCode} />
                                </label>
                                <label className="text-sm">
                                    Country
                                    <select
                                        value={form.country}
                                        onChange={(event) => update("country", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                    >
                                        {PROFILE_COUNTRIES.map((code) => (
                                            <option key={code} value={code}>
                                                {code}
                                            </option>
                                        ))}
                                    </select>
                                    <FieldError message={fieldErrors.country} />
                                </label>
                            </div>
                        </section>

                        <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                            <h2 className="text-lg font-semibold text-stone-950">Password</h2>
                            <p className="mt-1 text-sm text-stone-600">
                                Leave blank to keep your current password. Changing it signs you out on every device.
                            </p>
                            <div className="mt-4 grid gap-4 sm:grid-cols-2">
                                <label className="text-sm">
                                    Current password
                                    <input
                                        type="password"
                                        value={form.currentPassword}
                                        onChange={(event) => update("currentPassword", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="current-password"
                                    />
                                    <FieldError message={fieldErrors.currentPassword} />
                                </label>
                                <label className="text-sm">
                                    New password
                                    <input
                                        type="password"
                                        value={form.newPassword}
                                        onChange={(event) => update("newPassword", event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        autoComplete="new-password"
                                    />
                                    <FieldError message={fieldErrors.newPassword} />
                                </label>
                            </div>
                        </section>

                        <button
                            type="submit"
                            disabled={saving}
                            className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:bg-stone-400"
                        >
                            {saving ? "Saving…" : "Save account"}
                        </button>
                    </form>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default ProfilePage;

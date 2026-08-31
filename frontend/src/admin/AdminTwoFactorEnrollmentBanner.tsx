/**
 * Banner shown when an ADMIN session has not finished TOTP enrolment.
 *
 * `/api/admin/**` returns 403 with `code=ADMIN_2FA_REQUIRED` until enrolment is
 * confirmed. This banner links to the existing setup ceremony.
 */
import { Link } from "react-router";

/**
 * Renders the enrolment call-to-action for blocked admin API access.
 */
function AdminTwoFactorEnrollmentBanner() {
    return (
        <div
            role="status"
            className="rounded-md border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-stone-800"
        >
            <p className="font-semibold text-stone-950">Admin two-factor authentication is required</p>
            <p className="mt-1">
                Finish TOTP enrolment before using the admin console.{" "}
                <Link to="/2fa/setup" className="font-semibold text-amber-800 underline-offset-2 hover:underline">
                    Set up two-factor authentication
                </Link>
            </p>
        </div>
    );
}

export default AdminTwoFactorEnrollmentBanner;

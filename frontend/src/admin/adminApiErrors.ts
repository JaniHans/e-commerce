/**
 * Shared admin API problem-code helpers.
 *
 * Kept out of React component modules so Fast Refresh can remount UI files.
 */
export const ADMIN_2FA_REQUIRED_CODE = "ADMIN_2FA_REQUIRED";

/**
 * Whether an API error is the admin TOTP enrolment gate.
 *
 * @param error - Normalized client error, typically from an admin API helper.
 * @returns True when the problem code is {@link ADMIN_2FA_REQUIRED_CODE}.
 */
export function isAdminTwoFactorRequiredError(error: { problemCode?: string }): boolean {
    return error.problemCode === ADMIN_2FA_REQUIRED_CODE;
}

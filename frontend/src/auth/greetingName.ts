/**
 * Welcome greeting uses the profile first name only — never an email or Gmail login.
 */
export function greetingFirstName(value: string | null | undefined): string | undefined {
    const trimmed = value?.trim();
    if (!trimmed || trimmed.includes("@")) {
        return undefined;
    }
    return trimmed;
}

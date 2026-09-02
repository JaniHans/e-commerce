export type CaptchaAction = "register" | "forgot_password" | "login" | "contact";

export type CaptchaToken = string;

/**
 * Provider-neutral CAPTCHA boundary used by auth pages before public auth calls.
 */
export interface CaptchaProvider {
    execute(action: CaptchaAction): Promise<CaptchaToken | undefined>;
}

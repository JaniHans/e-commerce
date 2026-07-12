import type { CaptchaAction, CaptchaProvider, CaptchaToken } from "./types.ts";

type GoogleRecaptcha = {
    ready(callback: () => void): void;
    execute(siteKey: string, options: { readonly action: string }): Promise<string>;
};

declare global {
    interface Window {
        grecaptcha?: GoogleRecaptcha;
    }
}

const RECAPTCHA_SCRIPT_ID = "google-recaptcha-v3-script";
const LOCAL_PLACEHOLDER_SITE_KEY = "local-dev-site-key";

let scriptLoadPromise: Promise<void> | undefined;

class GoogleRecaptchaProvider implements CaptchaProvider {
    private readonly siteKey = import.meta.env.VITE_RECAPTCHA_SITE_KEY as string | undefined;

    async execute(action: CaptchaAction): Promise<CaptchaToken | undefined> {
        if (!this.siteKey || this.siteKey === LOCAL_PLACEHOLDER_SITE_KEY) {
            return undefined;
        }
        console.log(this.siteKey)
        await loadGoogleRecaptchaScript(this.siteKey);

        const grecaptcha = window.grecaptcha;
        if (!grecaptcha) {
            throw new Error("Google reCAPTCHA did not initialize");
        }

        return new Promise((resolve, reject) => {
            grecaptcha.ready(() => {
                grecaptcha.execute(this.siteKey as string, { action }).then(resolve).catch(reject);
            });
        });
    }
}

function loadGoogleRecaptchaScript(siteKey: string): Promise<void> {
    if (window.grecaptcha) {
        return Promise.resolve();
    }
    if (scriptLoadPromise) {
        return scriptLoadPromise;
    }

    scriptLoadPromise = new Promise((resolve, reject) => {
        const fail = (error: Error) => {
            scriptLoadPromise = undefined;
            reject(error);
        };
        const existingScript = document.getElementById(RECAPTCHA_SCRIPT_ID);
        if (existingScript) {
            if (window.grecaptcha) {
                resolve();
                return;
            }
            fail(new Error("Google reCAPTCHA did not initialize"));
            return;
        }

        const script = document.createElement("script");
        script.id = RECAPTCHA_SCRIPT_ID;
        script.async = true;
        script.defer = true;
        script.src = `https://www.google.com/recaptcha/api.js?render=${encodeURIComponent(siteKey)}`;
        script.addEventListener("load", () => {
            if (window.grecaptcha) {
                resolve();
                return;
            }
            fail(new Error("Google reCAPTCHA did not initialize"));
        }, { once: true });
        script.addEventListener("error", () => fail(new Error("Failed to load Google reCAPTCHA")), {
            once: true,
        });
        document.head.appendChild(script);
    });

    return scriptLoadPromise;
}

export const captchaProvider: CaptchaProvider = new GoogleRecaptchaProvider();

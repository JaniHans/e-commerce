/**
 * Public contact-form types aligned with docs/api/openapi.yaml.
 */
import type { ErrorResponse } from "../auth/types.ts";

export type ContactRequest = {
    name: string;
    email: string;
    subject: string;
    message: string;
    captchaToken?: string;
};

export type ContactFieldErrors = Partial<Record<"name" | "email" | "subject" | "message", string>>;

export type ContactSuccess = {
    kind: "accepted";
};

export type ContactResult = ContactSuccess | ErrorResponse;

/**
 * Public contact-form API client.
 */
import axios from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type { ContactRequest, ContactResult } from "./types.ts";

type ProblemBody = {
    title?: string;
    detail?: string;
    errors?: Record<string, string>;
};

/**
 * Type-safe client for POST /api/contact.
 */
class ContactApi {
    /**
     * Submits the contact form. Success is HTTP 202 with an empty body.
     */
    async submit(body: ContactRequest): Promise<ContactResult> {
        try {
            await httpClient.post<void>("/contact", body);
            return { kind: "accepted" };
        } catch (error) {
            return this.toErrorResponse(error);
        }
    }

    private toErrorResponse(error: unknown): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as ProblemBody;
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? "Could not send message",
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
                errors: problem?.errors,
            };
        }
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }
}

export const contactApi = new ContactApi();

/**
 * Length-capped store comment editor used for product-level comments and review replies.
 */
import { useState, type FormEvent } from "react";

const MAX_BODY_LENGTH = 2000;

type StaffCommentFormProps = {
    label: string;
    placeholder: string;
    submitLabel: string;
    disabled?: boolean;
    onSubmit: (body: string) => Promise<string | null>;
};

/**
 * Renders a store-comment textarea that clears after a successful submit.
 */
function StaffCommentForm({
    label,
    placeholder,
    submitLabel,
    disabled = false,
    onSubmit,
}: StaffCommentFormProps) {
    const [body, setBody] = useState("");
    const [saving, setSaving] = useState(false);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);

    async function handleSubmit(event: FormEvent): Promise<void> {
        event.preventDefault();
        const trimmed = body.trim();
        if (!trimmed) {
            setErrorMessage("Comment text is required.");
            return;
        }
        setSaving(true);
        setErrorMessage(null);
        const error = await onSubmit(trimmed);
        setSaving(false);
        if (error) {
            setErrorMessage(error);
            return;
        }
        setBody("");
    }

    return (
        <form onSubmit={(event) => void handleSubmit(event)} className="mt-3">
            <label className="block text-sm font-semibold text-stone-800">
                {label}
                <textarea
                    value={body}
                    rows={3}
                    maxLength={MAX_BODY_LENGTH}
                    disabled={saving || disabled}
                    placeholder={placeholder}
                    onChange={(event) => setBody(event.target.value)}
                    className="mt-2 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30 disabled:opacity-60"
                />
            </label>
            <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
                <span className="text-xs text-stone-500">
                    {body.length}/{MAX_BODY_LENGTH}
                </span>
                <button
                    type="submit"
                    disabled={saving || disabled || body.trim().length === 0}
                    className="rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:opacity-50"
                >
                    {saving ? "Posting…" : submitLabel}
                </button>
            </div>
            {errorMessage && (
                <p className="mt-2 text-xs text-red-600" role="alert">
                    {errorMessage}
                </p>
            )}
        </form>
    );
}

export default StaffCommentForm;

/**
 * NavBar product search with a debounced typeahead listbox.
 */
import { useEffect, useId, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { useNavigate } from "react-router";
import { productApi } from "../product/api.ts";
import {
    isProductError,
    productIdString,
    type CategoryNameSuggestionResponse,
    type ProductNameSuggestionResponse,
} from "../product/types.ts";

const DEBOUNCE_MS = 250;

export type SearchSuggestion =
    | { kind: "product"; id: string; name: string }
    | { kind: "category"; id: string; name: string };

type SearchTypeaheadProps = {
    /** Unique input id for the label. */
    inputId: string;
    /** Desktop sits in the main bar; mobile sits in the collapsed row. */
    variant: "desktop" | "mobile";
};

/**
 * Flattens API lists into one keyboard-navigable sequence.
 */
function flattenSuggestions(
    products: readonly ProductNameSuggestionResponse[],
    categories: readonly CategoryNameSuggestionResponse[],
): SearchSuggestion[] {
    const productItems: SearchSuggestion[] = products.map((product) => ({
        kind: "product",
        id: productIdString(product.id),
        name: product.name,
    }));
    const categoryItems: SearchSuggestion[] = categories.map((category) => ({
        kind: "category",
        id: String(category.id),
        name: category.name,
    }));
    return [...productItems, ...categoryItems];
}

/**
 * Loads typeahead rows, or an empty list when the API fails.
 */
async function requestSuggestions(q: string): Promise<SearchSuggestion[]> {
    const result = await productApi.getSuggestions(q);
    if (isProductError(result)) {
        return [];
    }
    return flattenSuggestions(result.products, result.categories);
}

/**
 * Debounced search input with listbox suggestions and /search fallback.
 */
function SearchTypeahead({ inputId, variant }: SearchTypeaheadProps) {
    const navigate = useNavigate();
    const listboxId = useId();
    const rootRef = useRef<HTMLFormElement>(null);
    const [query, setQuery] = useState("");
    const [suggestions, setSuggestions] = useState<SearchSuggestion[]>([]);
    const [open, setOpen] = useState(false);
    const [activeIndex, setActiveIndex] = useState(-1);

    useEffect(() => {
        const trimmed = query.trim();
        if (!trimmed) {
            return;
        }
        let cancelled = false;
        const timer = window.setTimeout(() => {
            void requestSuggestions(trimmed).then((items) => {
                if (cancelled) {
                    return;
                }
                setSuggestions(items);
                setOpen(items.length > 0);
                setActiveIndex(-1);
            });
        }, DEBOUNCE_MS);
        return () => {
            cancelled = true;
            window.clearTimeout(timer);
        };
    }, [query]);

    useEffect(() => {
        function onPointerDown(event: PointerEvent): void {
            if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
                setOpen(false);
                setActiveIndex(-1);
            }
        }
        document.addEventListener("pointerdown", onPointerDown);
        return () => document.removeEventListener("pointerdown", onPointerDown);
    }, []);

    function handleQueryChange(value: string): void {
        setQuery(value);
        if (!value.trim()) {
            setSuggestions([]);
            setOpen(false);
            setActiveIndex(-1);
        }
    }

    function goToSuggestion(item: SearchSuggestion): void {
        setOpen(false);
        setActiveIndex(-1);
        if (item.kind === "product") {
            navigate(`/product/${item.id}`);
            return;
        }
        navigate(`/product?categoryId=${item.id}`);
    }

    function handleSubmit(event: FormEvent<HTMLFormElement>): void {
        event.preventDefault();
        const selected = activeIndex >= 0 ? suggestions[activeIndex] : undefined;
        if (selected) {
            goToSuggestion(selected);
            return;
        }
        const q = query.trim();
        const params = new URLSearchParams();
        if (q) {
            params.set("q", q);
        }
        const encoded = params.toString();
        navigate(encoded ? `/search?${encoded}` : "/search");
        setOpen(false);
    }

    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>): void {
        if (event.key === "Escape") {
            event.preventDefault();
            setOpen(false);
            setActiveIndex(-1);
            return;
        }
        if (!open || suggestions.length === 0) {
            return;
        }
        if (event.key === "ArrowDown") {
            event.preventDefault();
            setActiveIndex((current) => (current + 1) % suggestions.length);
            return;
        }
        if (event.key === "ArrowUp") {
            event.preventDefault();
            setActiveIndex((current) => (current <= 0 ? suggestions.length - 1 : current - 1));
            return;
        }
        if (event.key === "Home") {
            event.preventDefault();
            setActiveIndex(0);
            return;
        }
        if (event.key === "End") {
            event.preventDefault();
            setActiveIndex(suggestions.length - 1);
        }
    }

    const expanded = open && suggestions.length > 0;
    const activeOptionId =
        activeIndex >= 0 ? `${listboxId}-option-${String(activeIndex)}` : undefined;
    const isDesktop = variant === "desktop";

    return (
        <form
            ref={rootRef}
            role="search"
            className={isDesktop ? "relative hidden min-w-0 flex-1 items-center md:flex" : "relative"}
            onSubmit={handleSubmit}
        >
            <label htmlFor={inputId} className="sr-only">
                Search products
            </label>
            {isDesktop ? (
                <div className="flex h-11 w-full items-center rounded-full border border-amber-200 bg-white px-4 shadow-inner">
                    <svg className="h-4 w-4 text-amber-700" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                        <path d="m21 21-4.35-4.35m2.35-5.15a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/>
                    </svg>
                    <input
                        id={inputId}
                        name="search"
                        type="search"
                        role="combobox"
                        autoComplete="off"
                        placeholder="Search candles"
                        value={query}
                        aria-expanded={expanded}
                        aria-controls={listboxId}
                        aria-activedescendant={activeOptionId}
                        aria-autocomplete="list"
                        aria-haspopup="listbox"
                        onChange={(event) => handleQueryChange(event.target.value)}
                        onKeyDown={handleKeyDown}
                        onFocus={() => {
                            if (suggestions.length > 0) {
                                setOpen(true);
                            }
                        }}
                        className="w-full bg-transparent px-3 text-sm text-stone-800 outline-none placeholder:text-stone-400"
                    />
                </div>
            ) : (
                <input
                    id={inputId}
                    name="search"
                    type="search"
                    role="combobox"
                    autoComplete="off"
                    placeholder="Search candles"
                    value={query}
                    aria-expanded={expanded}
                    aria-controls={listboxId}
                    aria-activedescendant={activeOptionId}
                    aria-autocomplete="list"
                    aria-haspopup="listbox"
                    onChange={(event) => handleQueryChange(event.target.value)}
                    onKeyDown={handleKeyDown}
                    onFocus={() => {
                        if (suggestions.length > 0) {
                            setOpen(true);
                        }
                    }}
                    className="w-full rounded-full border border-amber-200 bg-white px-4 py-2 text-sm text-stone-800 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-amber-500"
                />
            )}
            {expanded && (
                <ul
                    id={listboxId}
                    role="listbox"
                    className="absolute inset-x-0 top-full z-50 mt-1 max-h-72 max-w-[calc(100vw-1.5rem)] overflow-auto rounded-md border border-stone-200 bg-white py-1 shadow-lg"
                >
                    {suggestions.map((item, index) => {
                        const isActive = index === activeIndex;
                        return (
                            <li
                                key={`${item.kind}-${item.id}`}
                                id={`${listboxId}-option-${String(index)}`}
                                role="option"
                                aria-selected={isActive}
                                className={`cursor-pointer px-4 py-2 text-sm ${isActive ? "bg-amber-50 text-stone-950" : "text-stone-800"}`}
                                onMouseDown={(event) => {
                                    event.preventDefault();
                                    goToSuggestion(item);
                                }}
                            >
                                <span className="font-medium">{item.name}</span>
                                <span className="ml-2 text-xs uppercase tracking-wide text-stone-600">
                                    {item.kind === "product" ? "Product" : "Category"}
                                </span>
                            </li>
                        );
                    })}
                </ul>
            )}
        </form>
    );
}

export default SearchTypeahead;

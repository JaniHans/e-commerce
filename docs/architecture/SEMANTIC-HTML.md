/**
 * Semantic HTML and accessibility rationale for the Profumo storefront (SC-19.0).
 *
 * This is the explanation of the landmarks and heading rules, not a recitation of
 * WCAG numbers. Implementation lives in the React pages; this document is what
 * you walk through when asked why a tag is an `h1` or a `nav`.
 *
 * Official references:
 * - [HTML living standard — sections](https://html.spec.whatwg.org/multipage/sections.html)
 * - [MDN: heading elements](https://developer.mozilla.org/en-US/docs/Web/HTML/Element/Heading_Elements)
 * - [WAI-ARIA APG: disclosure](https://www.w3.org/WAI/ARIA/apg/patterns/disclosure/)
 * - [WAI-ARIA APG: combobox](https://www.w3.org/WAI/ARIA/apg/patterns/combobox/)
 * - [WCAG 2.2 Contrast (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)
 * - [WCAG 2.2 Resize Text](https://www.w3.org/WAI/WCAG22/Understanding/resize-text.html)
 */

## Landmarks

Each storefront page has one document outline:

1. `header` + `nav` — [NavBar.tsx](../../frontend/src/components/NavBar.tsx) is the site chrome (logo, search, cart, account).
2. `main` — the unique page content. Auth screens (login, register, password reset, 2FA verify) use `main` without the shop chrome so the form is the page, matching the original login design.
3. `footer` — company and visit links on shop and account pages.
4. `aside` — catalog filters, complementary to the product list, not a second `main`.
5. `section` — named blocks inside `main` (collections, reviews, checkout steps).

Account security and 2FA setup sit behind a signed-in session, so they use the same NavBar / `main` / Footer shell as the rest of the account area.

## Headings

Visual size and rank are independent. Tailwind classes set the size; the tag sets the outline.

- Exactly one `h1` per route. It names the page (product name on the PDP, "Shop candles" on the PLP, a visually hidden `h1` on home because the carousel is the hero).
- `h2`–`h6` follow without skipping. Footer column titles are `h2` because they come after the page `h1`. Filter labels that only look large stay `h2` under the PLP `h1`, not a second `h1`.
- Login, register, and 2FA verify used `h2` for visual weight with no `h1`. Those are now `h1`.

## Images

Meaningful photographs describe the subject, not the object key: product name plus brand or category via `productImageAlt`. Decorative SVGs in the NavBar and Footer are `aria-hidden` with an accessible name on the wrapping control. Inactive carousel slides use `alt=""` so screen readers skip duplicates.

## Keyboard

The search typeahead is a combobox: arrows move the active option, Enter selects, Escape dismisses. The cart preview is a disclosure that opens on click, not hover, so it works with a keyboard and on touch. Escape and an outside pointer close it.

## 200% zoom

Font sizes that were literal `px` (`text-[10px]`, `text-[11px]`) are rem so they scale with browser zoom. Tables drop `whitespace-nowrap` where it forced a horizontal scrollbar. Flex children use `min-w-0` so long product names wrap instead of clipping.

## Contrast

Body copy uses `text-stone-600` or darker on cream/white (above 4.5:1). Large headings use `text-stone-950`. Amber is a label accent (`text-amber-700` / `text-amber-800`), not the only colour of body text. White on `bg-stone-900` buttons meets large-text contrast.

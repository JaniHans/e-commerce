# HomePage Tailwind Brief

This brief is for `frontend/src/pages/HomePage.tsx`. The file is currently empty, so the right starting point is a layout and styling contract, not random utilities added ad hoc.

## 1. Brand direction

For honey candles, scented candles, and home decoration, the page should feel warm, tactile, and premium:

- Base background: soft cream or off-white, not pure white.
- Primary accent: amber / honey tones for calls to action and highlights.
- Secondary accent: muted olive or deep natural green for contrast and category emphasis.
- Text: dark stone / neutral rather than black.
- Borders: low-contrast warm gray.

Do not build this as a dark, high-saturation storefront. The product category suggests softness, warmth, and trust.

Relevant Tailwind docs:

- Colors: https://tailwindcss.com/docs/colors
- Background color: https://tailwindcss.com/docs/background-color
- Theme variables: https://tailwindcss.com/docs/configuration

## 2. Top bar structure

The top bar should be a sticky, lightly translucent strip with a bottom border. The production intent is:

- `sticky top-0` behavior so navigation stays available during scroll.
- Warm background with opacity rather than a flat solid block.
- `backdrop-blur` to separate the bar from product content below.
- A constrained inner container such as `max-w-7xl` with centered layout.
- Horizontal flex layout with three zones:
  1. brand / store title
  2. navigation placeholders like `RegisterPage`, `LoginPage`, `ProductsPage`
  3. product search field

The navigation placeholders should read like utility navigation, not like the main hero. Keep them compact, medium weight, and quiet until hover/focus.

Relevant Tailwind docs:

- Position: https://tailwindcss.com/docs/position
- Backdrop filter: https://tailwindcss.com/docs/backdrop-filter
- Border width: https://tailwindcss.com/docs/border-width
- Responsive design: https://tailwindcss.com/docs/responsive-design

## 3. Navigation styling intent

Your placeholder links should follow this behavior:

- Small-to-base text size.
- Horizontal spacing that scales up at `md` and `lg`.
- Neutral text by default.
- Amber or olive emphasis on hover.
- Visible keyboard focus ring.
- Slight color transition only; avoid exaggerated motion.

This is a commerce header. It should be scannable first, decorative second.

Relevant Tailwind docs:

- Font size: https://tailwindcss.com/docs/font-size
- Hover / focus states: https://tailwindcss.com/docs/hover-focus-and-other-states
- Outline style: https://tailwindcss.com/docs/outline-style

## 4. Search field styling intent

The search area should be the strongest interactive element inside the top bar after the brand:

- Full width on small screens.
- Constrained width on medium and large screens so it does not overpower navigation.
- Warm white background.
- Thin border with stronger border or ring on focus.
- Left icon slot if your component structure supports it.
- Search button or submit affordance in honey/amber tone.
- Placeholder text should be descriptive, for example referring to candles, scents, or decor.

Avoid these common mistakes:

- Search field too short to be useful.
- Search field visually identical to plain text links.
- No focus-visible styling.
- Oversaturated yellow that looks promotional rather than premium.

Relevant Tailwind docs:

- Width: https://tailwindcss.com/docs/width
- Min-width: https://tailwindcss.com/docs/min-width
- Border radius: https://tailwindcss.com/docs/border-radius
- Hover / focus states: https://tailwindcss.com/docs/hover-focus-and-other-states

## 5. Recommended responsive behavior

Mobile-first is the correct approach here:

- On small screens, stack brand, nav, and search vertically with comfortable gap.
- At `md`, move to a multi-row or partially inline layout if space allows.
- At `lg`, keep everything in one row.
- Do not keep a cramped single-line header on mobile.

If the placeholder links grow in count, treat them as a wrapping row or move them into a secondary nav bar. Do not let the search input collapse to an unusable width.

Relevant Tailwind docs:

- Responsive design: https://tailwindcss.com/docs/responsive-design
- Styling with utility classes: https://tailwindcss.com/docs/styling-with-utility-classes

## 6. Utility families you should be reaching for

If your current attempt is visually flat, the missing utility families are usually these:

- layout: `flex`, `items-center`, `justify-between`, `gap-*`, `flex-wrap`
- spacing: `px-*`, `py-*`, `mx-auto`, `max-w-*`
- surface: `bg-*`, `border-*`, `shadow-*`, `backdrop-*`
- type: `text-*`, `font-medium`, `tracking-normal`
- interaction: `hover:*`, `focus:*`, `focus-visible:*`, `transition-colors`
- responsive: `md:*`, `lg:*`

That is the right Tailwind mental model. Compose small utilities around layout, state, and hierarchy instead of trying to invent one large semantic CSS block.

## 7. Production constraints

Hold yourself to these checks:

- Header remains readable at mobile width.
- Search remains usable at mobile width.
- Keyboard focus is visible on every interactive control.
- Color contrast is still readable on warm backgrounds.
- Placeholder links do not compete visually with the primary shopping actions.

## 8. Teacher questions

Answer these before you write utilities into `HomePage.tsx`:

1. Which element should visually dominate the top bar: the navigation placeholders or the product search, and why would that choice better match an e-commerce user task?
2. At the `sm` breakpoint, what breaks first if you force brand, nav, and search into one row?
3. Which exact utility families from the docs above are you currently missing: layout, surface, interaction, or responsive behavior?

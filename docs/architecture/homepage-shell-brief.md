# Homepage Shell Brief

## Goal

Design a minimal ecommerce homepage for a beeswax candle shop that establishes the reusable SPA shell for:

- home
- login
- register
- future product and cart pages

The homepage should borrow the structural discipline of `arvutitark.ee/en`, but the visual language must be much quieter and more premium because the product is not electronics. The correct translation is:

- keep the strong header structure
- reduce component count
- increase whitespace
- replace promotional density with product warmth and trust

## What is wrong in the current implementation

Current mismatch in [HomePage.tsx](C:/Users/ThinkpadT580/Desktop/i-love-shopping1/frontend/src/pages/HomePage.tsx:1):

- there is no reusable page shell
- there is no header hierarchy
- there is no search region
- there is no visual relation to the logo
- login and register links are standalone text instead of account actions

Current mismatch in [LoginPage.tsx](C:/Users/ThinkpadT580/Desktop/i-love-shopping1/frontend/src/pages/LoginPage.tsx:1) and [RegisterPage.tsx](C:/Users/ThinkpadT580/Desktop/i-love-shopping1/frontend/src/pages/RegisterPage.tsx:1):

- both pages use a pink background that conflicts with the logo palette
- both pages feel disconnected from the future store shell
- both pages are centered correctly for auth, but they are not yet visually anchored to the store brand
- for the current phase, correct only the visual palette there and keep the existing HTML structure unchanged

## Visual direction from the logo

The attached logo establishes the brand system already:

- base background: warm white, not pure stark white everywhere
- primary accent: beeswax beige / honeycomb sand
- text anchor: black or near-black
- line language: thin borders, not heavy card stacks
- mood: natural, restrained, artisanal, premium

This means your homepage should avoid:

- saturated pink, purple, or blue as dominant surfaces
- large glossy marketing gradients
- thick shadows on every block
- crowded multi-row promotional strips

## Reusable shell contract

Every top-level page should inherit the same outer structure:

1. top header band
2. main navigation row
3. centered page container
4. section rhythm with consistent vertical spacing
5. simple footer

The shell should stay stable while the page center changes.

That means:

- `HomePage` uses the full shell
- `LoginPage` and `RegisterPage` keep the same header and footer but place the auth card in the center area
- future product pages reuse the same header search and account/cart area

## Header architecture

You asked for three zones. Keep them exactly that way.

### Left zone

- logo linked to homepage
- product hamburger beside or near the logo

Design rule:

- the logo must be the first visual signal
- the hamburger should not compete with the logo
- both items should align on one clean baseline

### Middle zone

- search form remains always visible, including mobile

Design rule:

- this is the primary utility action, so it should visually own the center
- on mobile, reduce surrounding chrome before reducing search visibility

### Right zone

- login icon action
- register icon action
- cart icon action

Design rule:

- these should read as compact utility actions, not primary call-to-action buttons
- use a consistent icon container treatment, not three unrelated styles

## Homepage section order

Use a restrained sequence:

1. header
2. hero/product image carousel placeholder
3. short brand story / family story
4. footer

This is enough for version one.

Do not add:

- newsletter block yet
- testimonials yet
- category grids yet
- promotional ribbons yet

## Hero / carousel guidance

You said to leave the carousel functionally empty for now. That is correct.

But the placeholder still needs structural quality:

- reserve a stable height so layout does not jump later
- use a warm neutral image surface or framed placeholder area
- include visual space for future candles, bundles, and seasonal imagery

The placeholder should feel intentional, not like a missing component.

## Family story section

This section should do one job only: explain the origin of the shop with warmth and trust.

Keep it narrow and readable:

- one small section label if needed
- one heading
- one short body block
- optionally one supporting image later

Production rule:

- the story should be readable within a moderate text width, not full browser width

## Footer guidance

Keep the footer quiet:

- contact placeholder
- Facebook placeholder
- Instagram placeholder
- possibly address or email placeholder

Do not turn the footer into a sitemap yet.

## Tailwind implementation direction

When you implement this, force consistency through a small number of recurring decisions:

- one max-width strategy for the shell container
- one horizontal padding strategy across sections
- one border color family
- one background surface family
- one text hierarchy
- one icon button pattern

Your objective is not to decorate each section separately. Your objective is to make every page feel like it belongs to the same system.

The most relevant Tailwind areas to apply are:

- theme tokens and colors
- max-width and spacing
- flex layout
- responsive visibility rules
- border and ring treatment
- object-fit and overflow for the future carousel area

## Production-level constraints

Apply these constraints while you build:

- the search input must remain visible on mobile
- the header must not wrap into a broken two-line utility bar
- the logo must remain legible at smaller widths
- icon actions need accessible names
- placeholder sections must preserve layout even before data arrives
- auth pages should inherit the same shell language even if their center content differs

## The correction path

Make the corrections in this order:

1. establish the shell
2. replace the current pink/auth palette with the logo palette
3. make the homepage header structurally correct
4. reserve the carousel region
5. add the brand story section
6. finish the minimal footer

If you reverse that order, you will likely produce local styling that you later need to throw away.

## Official documentation to use

Tailwind CSS:

- Theme and design tokens: https://tailwindcss.com/docs/theme
- Colors: https://tailwindcss.com/docs/colors
- Spacing: https://tailwindcss.com/docs/spacing
- Max width: https://tailwindcss.com/docs/max-width
- Responsive design: https://tailwindcss.com/docs/responsive-design
- Flexbox: https://tailwindcss.com/docs/flex
- Border radius: https://tailwindcss.com/docs/border-radius
- Box shadow: https://tailwindcss.com/docs/box-shadow

React Router:

- Navigation with `Link`: https://reactrouter.com/start/declarative/navigating

Accessibility reference:

- MDN forms and labels: https://developer.mozilla.org/en-US/docs/Learn_web_development/Extensions/Forms
- MDN images and alt text: https://developer.mozilla.org/en-US/docs/Learn/Accessibility/HTML

## Your next implementation check

Before touching the homepage markup, answer these three questions for yourself:

1. Which single container width will every page share so the shell does not drift section by section?
2. Which three brand colors from the logo are your actual system colors, instead of arbitrary Tailwind defaults?
3. What stays visible first on mobile when width gets tight: logo, search, or account actions?

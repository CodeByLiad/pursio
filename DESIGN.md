# Pursio design system (Home screen, v1)

Source of truth for the visual design. Prototype: `design/home-combined.html`. Structure comes from the approved wireframes (`design/wireframes/index.html`, Home frames). Android, Material 3 structure, Jetpack Compose.

## How it was made

- **Structure:** the wireframe Home frames (safe to spend, status, pace chart with table view, review banner, recent list, 4-tab nav and one FAB).
- **Research:** Mobbin finance and tracking apps, iOS only because Mobbin has no Android. Patterns taken: Fitbit's right-hand axis with a labelled goal line, Copilot's labelled reference line, Instagram and Fitbit's plain-language subline under a big figure, Neo's category lists. Notes in `docs/RESEARCH.md`.
- **Rules applied:** Impeccable Android reference and craft floor, and the taste skill's app-screen chapter (colour on data, flat surfaces, charts with a scale and a direct label, honest numbers, no resting shadows).
- **Chosen by the owner:** Day Bars chart, Editorial headline, Bento-style navigation, then the Crisp shape set. Dark themes share one charcoal base.

## Layout (360 x 760 dp reference)

1. Top bar: wordmark (muted), bell and profile buttons, 48 dp each.
2. Headline: "You can spend today", amount 64 sp / 800, then two lines: status icon plus "$16.60 under the ideal pace", and "$349.60 left · 19 days to go" with "View as table".
3. Day Bars chart: one bar per day for the month, today's bar in the accent, future days as faint stubs, dashed ideal line labelled "Ideal $18.50", right-hand axis $0 to $30 with three faint gridlines.
4. Review bar (snackbar style, action "Review") or, when over pace, a tonal note with the reason and "Why?".
5. Recent: two rows, icon, name, category and day, signed amount, source tag (Notif, AI, Manual).
6. Floating Bento navigation (Home, Plan, Bills, More) with the "+" FAB beside it (default; the flat Crisp bar is an alternative).
7. AI button: small (34 dp circle, 48 dp touch area), draggable, snaps to the nearest screen edge when released, never over the nav. Tap opens the AI chat; if no API key or local model is set up, a bottom sheet asks to add a key or download a model first.

The numbers are one model: limit = money left / days left including today, ideal = month budget / 30. The prototype's example uses a $555 month budget.

## Shape (Bento default, Crisp alternative)

Cards 14, review bar 12, icon buttons 12, source tags 4, chart bars 3. Nav is flat, docked, with a 1 px top line and a 3 px accent bar over the active tab (no tonal pill). FAB 52 dp, radius 14, no shadow. No resting shadows anywhere.

## Type

Headline and top bar: Schibsted Grotesk (swap for a bundled face in Compose). Body and labels: Rubik. Tabular figures for all amounts, proportional for the big headline. Minimum text 11 sp. Map to the Material type scale when built: Display (headline), Title, Body, Label.

## Themes

Ten themes, each with a light and a dark version. Light themes share the Pampas ground (#F4F3EE, white cards). Dark themes share one charcoal base (ground #121214, surface #1B1B1E, raised #26262A, line #2E2E33, text #F2F2F3, muted #8F8F97).

The nine colour themes are built the same way: one vivid colour for buttons, highlights and the pouch, with text tinted towards it. Graphite is near-black with a red-orange accent.

| Theme | Stored id | Light | Dark |
| --- | --- | --- | --- |
| Orange | orange | #D4580A | #F59A4D |
| Red | red | #D32F2F | #FF6F66 |
| Blue (default) | porcelain | #2F5BE8 | #7E9BFF |
| Green | matcha | #22863A | #5FCB74 |
| Yellow (dark text on it) | honey | #F2B705 | #F5C542 |
| Purple | purple | #7441E0 | #A98BFF |
| Pink | pink | #D6246E | #FF6FAE |
| Cyan | cyan | #067A99 | #3CC8E8 |
| Ocean green | lagoon | #087F66 | #2FC9A0 |
| Graphite | graphite | #1F1F23, accent #FF4D2E | #E6E6E8, accent #FF6B45 |

Status colours: ok and warn are darkened on light grounds to keep 4.5:1. The app icon is the home screen's pouch, cream on orange.

## Rules

- Colour carries data and the one primary action. Chrome stays neutral.
- Status is always icon plus words.
- Charts have a scale, a direct label for the reference line, and no legend when one series says it all.
- Numbers must reconcile (limit, ideal, left, bars).
- Touch targets 48 dp, text at least 11 sp, contrast at least 4.5:1 for text.
- Dark is a designed scheme, not an inversion.

## Known deviations and open items

- The nav is custom (flat, accent bar) instead of the stock Material 3 navigation bar with its pill indicator, to avoid the Expressive look. Re-check against Compose `NavigationBar` when built.
- Fonts load from Google Fonts in the prototype. Bundle them in the app (F-Droid build, no network).
- The prototype is web and was checked in Edge screenshots, not on an emulator. Verify on a device when the app exists.
- Other screens are not yet restyled. This file covers Home only.

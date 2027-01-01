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

Roundo for everything (SIL Open Font License, bundled in `res/font`, licence in `assets/licenses`). The ৳ sign comes from the phone's own font. Tabular figures for amounts. Minimum text 11 sp. Map to the Material type scale.

## Themes

Fifteen themes, each with a light and a dark version. Every light theme sits on Pampas (#F4F3EE, white cards) and every dark theme on one charcoal (ground #121214, surface #1B1B1E). The ground is never tinted.

Fourteen themes are a colour pair chosen by the owner. The first colour is on the big button and the circle on Home, its partner on the four buttons under it; each is written on the other. When the first colour would vanish into the ground (contrast under 2:1) the two swap. Coloured text is moved towards black or white only as far as it takes to read at 4.5:1. Graphite is near-black with a red-orange accent, unchanged.

| Theme | Stored id | First | Partner |
| --- | --- | --- | --- |
| Royal blue (default) | royalblue | #014BAA | #F8F3F0 |
| Candy red | candyred | #FF1744 | #E8FFF5 |
| Orange | orange | #EC5E27 | #FDFDF1 |
| Blaze orange | blaze | #FF6700 | #070D0D |
| Wine red | winered | #7F011F | #F5EBD0 |
| Cherry | cherry | #890149 | #F3F3E7 |
| Plum | plum | #381932 | #FFF3E6 |
| Midnight indigo | indigo | #282B4A | #EEEBDA |
| Ultra violet | ultraviolet | #7F00FF | #EFFF00 |
| Cyan | cyan | #00E5FF | #111111 |
| Forest | forest | #064734 | #E0FFC2 |
| Neon venom | neonvenom | #39FF14 | #1A1A1A |
| Lime | lime | #C6FF33 | #000000 |
| Rich black | richblack | #010B13 | #EBF1F5 |
| Graphite | graphite | #1F1F23, accent #FF4D2E | #E6E6E8, accent #FF6B45 |

Older stored names move to their nearest relative. Status colours: ok and warn are darkened on light grounds to keep 4.5:1. The app icon is a pouch, cream on orange.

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

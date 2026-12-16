# Pursio: Design brief and screen inventory

Input for the wireframe step. Status: draft 0.1, 2026-12-16. Wireframes are low-fidelity, grayscale and for structure only. Visual identity comes after the structure is approved.

## Design direction (to confirm)

- **Feel:** calm, clear and a little friendly. A finance tool people open daily, not a bank. No guilt, streak pressure or alarm-red walls.
- **Platform:** Android, Material 3. Bottom navigation, a floating add button, bottom sheets and predictive back.
- **Audience:** students first. Large numbers, short copy, minimal jargon, thumb-reachable actions.
- **Identity inputs:** the name Pursio suggests a purse or pouch. The icon concept is a minimal rounded pouch or coin purse. Palette and type are decided after wireframes.
- **Accessibility:** contrast AA, 48 dp targets, text scaling to 200%, no colour-only status, a table alternative for every chart.

## Navigation

Material 3 navigation bar with 4 destinations, plus one floating action button for adding. (The earlier draft had a centred "+" tab. Material allows one FAB and treats a centre tab as an iOS pattern, so it was replaced.) On wide screens the bar becomes a navigation rail.

| Tab | Purpose |
|---|---|
| Home | Safe-to-spend, pace chart, recent items, setup checklist |
| Plan | Category budgets, daily and monthly limits, goals (segmented control) |
| Bills | Recurring items, upcoming, calendar |
| More | Transactions, review inbox, accounts, groups, debts, reports, net worth, assistant, import and export, settings |
| FAB: Add | Quick-add bottom sheet (also from a Quick Settings tile, widget and shortcut) |

Open questions for wireframe review are listed at the end of `design/wireframes/index.html`.

## Screen inventory

### Onboarding (all skippable)
1. Welcome (with Skip)
2. Language and country
3. Currency and number format
4. Income pattern (fixed, irregular, none) and amount range
5. First account (optional)
6. Auto-capture setup: notifications, SMS (optional, with plain-language explanation)
7. AI setup: none, own API key, local model (optional)
8. App lock: PIN and biometrics (optional)
9. Done, landing on Home

### Core
10. Home
11. Quick-add sheet (expense, income, transfer)
12. Transaction list with search and filters
13. Transaction detail and edit
14. Review inbox (needs-review list) and review item
15. Accounts list, account detail, add and edit account, transfer

### Planning
16. Budget overview (month)
17. Category budget detail and edit
18. Daily limit detail with "why did this change" explanation
19. AI budget proposal (review, edit, accept)
20. Goals list
21. Goal detail and create or edit goal
22. Goal plan (multi-goal allocation view)

### Bills and recurring
23. Bills list (grouped by cadence) and calendar toggle
24. Add or edit recurring item
25. Reminder settings

### Social
26. Groups list
27. Group detail (entries, balances)
28. Add split expense (equal, exact, percent, shares, itemised)
29. Settle up
30. Share summary and QR merge (send and receive)
31. Debts and loans list, detail, add

### Insight
32. Reports (spending by category, trend, income vs expense)
33. Net worth
34. Assistant (suggested prompts, answers, AI-labelled)

### Settings and system
35. Settings home
36. Security (lock, timeout, screenshot blocking)
37. Auto-capture settings (allowed apps and senders, parser pack, learned rules, retention)
38. IMAP setup (optional)
39. AI settings (provider, key, local model download and device check)
40. Sync and backup (folder or WebDAV, passphrase, status)
41. Import and export
42. Privacy ledger
43. Categories and tags manager
44. About, licence, donate

### States to wireframe for the key screens
Empty (no data), loading, error, offline, locked, and "AI unavailable" fallbacks, plus first-time hints.

## Wireframe deliverable

- A single browsable HTML file (low fidelity, phone-width frames) covering the key flows: onboarding, Home, Quick-add, Budget with AI proposal, Goals, Bills, Splits, Review inbox, Settings and Privacy ledger.
- Each frame is annotated with its purpose and the PRD requirement IDs it covers.
- The user reviews and approves before any implementation starts.

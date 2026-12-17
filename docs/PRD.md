# Pursio: Product Requirements Document

| | |
|---|---|
| Product | Pursio by Aevonex |
| Version | 0.2 (self-reviewed, see section 15) |
| Date | 2026-12-16 |
| Owner | Liad (Aevonex) |
| Status | Draft for review. Wireframes and implementation have not started. |

Supporting documents: [DECISIONS](DECISIONS.md) (interview record), [RESEARCH](RESEARCH.md) (UI research), [ARCHITECTURE](ARCHITECTURE.md) (technical design).

---

## 1. Summary

Pursio is a free, open-source personal finance manager for Android, built for students and everyday people. It runs fully offline, keeps all data encrypted on the phone, and can log transactions automatically from bank SMS and notifications. A rules engine sets daily and monthly spending limits and savings-goal contributions. An optional AI layer, using the user's own API key or a model downloaded to the device, proposes budgets and plans that the rules engine validates and enforces.

It ships through FOSS stores such as F-Droid as one complete release, funded by donations. It has no ads, accounts, analytics or proprietary SDKs.

## 2. Problem

Students and first-time earners have irregular money, little budgeting experience, and little patience for data entry. Existing apps fail them in four ways:

1. **They are bank-sync products** that need cloud accounts, which most banks outside a few countries do not support, and which many users do not trust.
2. **They are slow to use**, so people stop logging within weeks.
3. **They show history but give no guidance** on what is safe to spend today.
4. **They monetize with ads, subscriptions or data**, which conflicts with the privacy people expect from a finance tool.

## 3. Goals and non-goals

### Goals
- G1. Answer "how much can I spend today?" within one glance of opening the app.
- G2. Make logging a transaction take under 5 seconds, or zero seconds through auto-capture.
- G3. Work fully and usefully with no internet, no account and no AI.
- G4. Make budgets and savings plans automatic: the user states income, bills and goals, and the app proposes and maintains limits.
- G5. Keep all user data on the device, encrypted, with optional user-controlled sync.
- G6. Work in any country and currency through a generic parser and community parser packs.
- G7. Meet F-Droid inclusion rules (fully FOSS, reproducible build).

### Non-goals
- Bank account linking, open banking or aggregators.
- Moving money, payments, or any regulated financial service.
- Investment tracking, crypto wallets, tax filing or business accounting.
- iOS, web or desktop clients.
- A Pursio-operated server, user accounts, or hosted sync.
- Ads, paid tiers or telemetry.
- Personalised investment or tax advice. Pursio gives budgeting guidance only and says so.

## 4. Users

| Persona | Description | Needs |
|---|---|---|
| **Student (primary)** | 17 to 25, irregular allowance or part-time income, mid-range or budget Android phone, often a shared flat | Safe-to-spend number, bill reminders, split expenses, low effort, works on a weak phone |
| **Early-career earner** | 22 to 35, salary, rent, some subscriptions, saving for a goal | Budgets by category, multiple goals, reports |
| **Privacy-minded user** | Any age, uses F-Droid, distrusts cloud apps | No tracking, encrypted data, open code, own-key AI or local AI |

## 5. Product principles

1. Offline-first and private by default.
2. The rules engine is the baseline. AI is optional and cannot break the app.
3. AI proposes, the user approves, the rules engine enforces.
4. Every automatic action is visible, explained and reversible.
5. Fast to use, calm to read. No dark patterns, streak guilt or nagging.
6. Any country, any currency.

## 6. Scope: the complete release

The product ships as one release. The work is staged internally (section 13).

### 6.1 Onboarding and setup (F-ONB)
- F-ONB-1. A first-run flow with a **Skip** control visible on every step. Skipping reaches the home screen with sensible defaults.
- F-ONB-2. Steps: language and country, currency, income pattern (fixed, irregular, none), optional first account, optional auto-capture permissions, optional AI setup, optional app lock.
- F-ONB-3. Skipped steps appear as a dismissible **setup checklist** on the home screen and in settings.
- F-ONB-4. Country selection pre-selects currency, number and date formats, and the matching parser pack.

### 6.2 Accounts (F-ACC)
- F-ACC-1. Account types: cash, bank, e-wallet, credit card, savings, loan.
- F-ACC-2. Per-account balance, with a manual "adjust balance" entry that records a reconciliation transaction.
- F-ACC-3. Transfers between accounts (not counted as income or expense).
- F-ACC-4. Multi-currency: each account has one currency. Totals in the user's home currency convert using a **user-entered rate per currency pair**, each stamped with the date it was set. There is no online rate lookup at launch, which keeps the "no network" promise simple. The UI shows when a rate is old.

### 6.3 Transactions (F-TXN)
- F-TXN-1. Quick-add sheet: number pad, expense/income/transfer control, category chips, optional note, date defaulting to today.
- F-TXN-2. Edit, delete (soft delete with undo), duplicate, split a transaction across categories.
- F-TXN-3. Search and filter by text, date, category, account, amount, tag, source (manual, SMS, notification, email, import, AI-parsed).
- F-TXN-4. Default categories localised per language, fully customisable (name, icon, colour, parent).
- F-TXN-5. Tags and a notes field. Optional receipt photo stored locally and encrypted.
- F-TXN-6. **Fast entry surfaces** outside the app: a Quick Settings tile and a home-screen widget that open the quick-add sheet directly, plus an Android app shortcut. These support the under-5-second goal.

### 6.4 Budgets and limits (F-BUD)
- F-BUD-1. Monthly budget per category and overall, with progress, remaining and status.
- F-BUD-2. **Safe-to-spend today** is the app's single headline number. Definition: *spendable pool* ÷ *days left in the period (including today)*, plus or minus today's carry-over. The pool is the balance of the accounts the user marks as "spending accounts", plus **confirmed** income expected before the period ends (income the user has scheduled or marked as certain; irregular or unconfirmed income is never counted), minus unpaid committed bills due in the period, minus goal contributions due in the period, minus an optional safety buffer. Safe-to-spend is the overall daily limit. Category daily limits are optional and sit underneath it.
- F-BUD-3. **Daily and monthly spend limits**, set by the rules engine (section 7) and optionally edited by the user.
- F-BUD-4. **Auto-adjustment**: when the user overspends or underspends, the difference is spread across the remaining days of the period, so later daily limits go down or up. A single day's limit never moves by more than a cap (default 20%) per recalculation. Any remainder carries to the next day, and if the pool would go negative the app says so plainly instead of hiding it. Every adjustment writes a one-line explanation the user can open.
- F-BUD-5. Alerts at configurable thresholds (default 80% and 100%), plus an end-of-month risk warning ("at this pace you will run out on the 24th").
- F-BUD-6. Budget status never relies on colour alone. It uses an icon and a text label as well.
- F-BUD-7. **Budget period start day.** The user chooses the day the period starts (default the 1st), so students paid on an allowance day or workers paid on the 25th get periods that match their money. All period maths uses this setting.

### 6.5 Savings goals (F-GOAL)
- F-GOAL-1. Multiple goals, each with a name, icon, target amount, optional deadline, priority, and linked account (optional).
- F-GOAL-2. Contributions can be manual or automatic (a monthly allocation computed by the rules engine).
- F-GOAL-3. Progress ring, saved versus target, projected completion date, and an on-track status.
- F-GOAL-4. Goal allocations reduce safe-to-spend, so saving is planned rather than leftover.
- F-GOAL-5. When income or spending changes, the allocation plan is recalculated with the same explanation line as budgets.

### 6.6 Recurring items and bills (F-BILL)
- F-BILL-1. Recurring income and expenses with cadence (daily, weekly, biweekly, monthly, yearly, custom), start and end dates.
- F-BILL-2. Bills view grouped by cadence, with a "due this month" total and a calendar toggle.
- F-BILL-3. Reminders by local notification, N days before due (default 2).
- F-BILL-4. One-tap "mark paid", which creates the transaction. Detected recurring patterns are suggested, never created silently.

### 6.7 Split and shared expenses (F-SPLIT)
- F-SPLIT-1. Groups with named members (members do not need the app).
- F-SPLIT-2. Equal, exact, percentage and share-based splits. Itemised splits for a bill.
- F-SPLIT-3. Balances view: who owes whom, with an optional "simplify debts" mode.
- F-SPLIT-4. Settle-up entries record payments between members.
- F-SPLIT-5. **Primary model:** the group ledger lives on one phone, and the user shares a balance summary as text or an image.
- F-SPLIT-6. **Peer-to-peer model:** members who have Pursio can merge a group ledger in person by QR code (Bluetooth and Wi-Fi Direct are stretch options, see Open questions). Merging is conflict-safe and deterministic (section 10).

- F-SPLIT-7. **Only your share counts as your spending.** If you pay a shared bill, your own expense is your share, and the rest is recorded as money others owe you (a receivable), not as spending. Settlements move that receivable, not your category totals.

### 6.8 Debts and loans (F-DEBT)
- F-DEBT-1. Money lent and borrowed, with person, amount, date, optional due date and interest note.
- F-DEBT-2. Part-payments, a settled state, and reminders.
- F-DEBT-3. Debts roll up into net worth and are separate from split-group balances.

### 6.9 Reports and charts (F-REP)
- F-REP-1. Month and custom-range reports: spending by category, income versus expense, trend over time, top merchants.
- F-REP-2. Net worth over time across accounts and debts.
- F-REP-3. Charts are accessible: each chart has a data table alternative and a text summary.
- F-REP-4. Export a report as PDF or image.

### 6.10 Auto-capture (F-CAP)
- F-CAP-1. **SMS** (opt-in): reads incoming messages from sender IDs the user approves. It never uploads or stores unrelated messages.
- F-CAP-2. **Notifications** (opt-in, default method): a notification listener reads posts from user-selected apps (banking, wallet, email). Only apps the user ticks are read.
- F-CAP-3. **Email via IMAP** (optional): server, port, username and an app password stored in the encrypted keystore. The app reads only folders and senders the user selects.
- F-CAP-4. Parsing pipeline, in order: (1) the user's learned local rules, (2) the country's parser pack, (3) the generic amount/merchant/direction parser, (4) the AI parser if enabled, (5) the "Needs review" inbox.
- F-CAP-5. If AI is enabled, unparsed or low-confidence messages go to the AI parser **instead of** the review inbox. Results are auto-logged and tagged **AI-parsed** with Edit and Undo. Results below the confidence threshold still go to the review inbox.
- F-CAP-6. If AI is not enabled, unparsed messages go to the review inbox. When the user confirms or corrects one, the app saves a **local rule** for that sender's format.
- F-CAP-7. Duplicate detection across SMS, notification and email for the same event (same amount, account hint and a short time window).
- F-CAP-8. OTPs, balances-only alerts and promotional messages are filtered out before any parsing and never stored.
- F-CAP-9. Raw message text is kept only in a configurable short-lived buffer (default 7 days) for review and undo, then deleted.
- F-CAP-10. **Redaction before any cloud call.** Before a message is sent to a cloud AI provider, the app masks account and card numbers, phone numbers, personal names it can detect, and running balances. It sends only what the parser needs (amount, direction, merchant text, date). A local model receives the same redacted text. The user can preview exactly what would be sent.
- F-CAP-11. **Guided permission setup.** Recent Android versions restrict notification-listener and SMS access for apps installed outside the Play Store (a "restricted settings" step that the user must allow manually). The app detects this and walks the user through it with screenshots-free, plain-language steps, and falls back to manual entry if the user declines. Because the notification listener can also read the notification from the SMS and email apps, the SMS permission is optional and shown as a secondary choice.

### 6.11 AI features (F-AI)
Covered in section 7.

### 6.12 Import and export (F-IO)
- F-IO-1. CSV import with column mapping and a preview. Bank statement import from CSV (and OFX/QIF if time allows).
- F-IO-2. CSV export of transactions, budgets and goals.
- F-IO-3. Full encrypted backup file (see sync).

### 6.13 Sync and backup (F-SYNC)
- F-SYNC-1. Manual encrypted backup and restore to any location (SAF).
- F-SYNC-2. Optional **user-chosen sync** through a WebDAV/Nextcloud folder or a Syncthing-shared folder. There is no Pursio server.
- F-SYNC-3. Sync is end-to-end encrypted with a user passphrase. The sync target only ever sees ciphertext.
- F-SYNC-4. Conflict handling is deterministic (section 10).

### 6.14 Security and privacy (F-SEC)
- F-SEC-1. App lock with PIN and optional biometrics, with a configurable auto-lock timeout.
- F-SEC-2. Database encrypted at rest (SQLCipher). Key protected by the Android Keystore and, if the user sets a PIN, bound to it.
- F-SEC-3. Screenshots and the recents preview are blocked on sensitive screens, and the setting can be turned off.
- F-SEC-4. Backups and sync payloads are encrypted.
- F-SEC-5. No analytics, crash-reporting SDKs, ad IDs or third-party network calls. Network use is limited to features the user turns on (own-key AI, IMAP, sync, model download, optional rates).
- F-SEC-6. A **Privacy ledger** screen lists exactly what leaves the device and why, and shows "nothing" when nothing does.

### 6.15 Settings and other
- Light and dark themes, dynamic colour on supported devices, text scaling, localisation, TalkBack support, a data-wipe option, and an About screen with the licence and donation links.

## 7. Budget engine and AI design

### 7.1 Rules engine (always on)
Inputs: income (actual and expected), accounts, committed bills, goal targets and deadlines, category history, period dates.

Outputs: category budgets, a daily and monthly limit, goal allocations, safe-to-spend.

Baseline method, deterministic and explainable:
1. Subtract committed bills and minimum goal contributions from expected income.
2. Allocate the remainder across category budgets using the user's history, or a country-neutral 50/30/20 starting template when there is none.
3. Derive the daily limit from the remaining flexible budget and the remaining days.
4. Re-run after each spend and at the start of each period. Cap any single adjustment per day to avoid whiplash (default ±20% of the daily limit).
5. Record an explanation for every change.

### 7.2 AI layer (optional)
AI sources: the user's own API key (cloud) or a local model downloaded in the app. If neither is set up, no AI feature is shown as available, and nothing breaks.

AI jobs:
- **Generate a budget plan** from income, bills, goals and history.
- **Plan multiple savings goals** for different purposes, balancing priority, deadline and income.
- **Propose limit adjustments** with a reason.
- **Parse unrecognised alerts** (section 6.10).
- **Answer questions** about the user's own spending (assistant).

Contract:
- The AI returns **structured output** that matches a strict schema (a plan, a list of limits, a list of allocations, a reason string).
- The rules engine **validates** the output: limits must fit within income minus commitments, no goal below its minimum, no negative values, totals reconcile. Invalid output is rejected, and the rules-engine plan is used.
- Budget plans from the AI are shown as a **proposal** that the user accepts, edits or rejects. **Decided:** the user approves the first plan. After that, the rules engine adjusts daily limits automatically within the caps in F-BUD-4, and any larger change (new category budgets, goal re-allocation, a change of more than the cap) is shown as a new proposal that needs approval. The user can switch automatic maintenance off at any time.
- Every AI-originated value is labelled in the UI, and every automatic change has an explanation line.
- Only the minimum needed data is sent to a cloud API (aggregated figures for planning, a single **redacted** message for parsing, see F-CAP-10), and the Privacy ledger records each send with the exact payload. A local model sends nothing.

### 7.3 Local model constraints
- Offered as an optional download inside the app, from a source the user can inspect, with a checksum.
- The app shows the size, the RAM it needs, and a device check before download.
- It runs through llama.cpp, with a small quantised instruct model by default.
- Devices below the minimum spec are told the local model is not recommended, and can still use the rules engine or their own API key.
- Local inference needs a 64-bit ARM device (arm64-v8a). Other devices see the option as unavailable.
- Only models with a licence that allows redistribution and use are offered, and the licence is shown before download. Some popular small models carry custom terms, so each candidate's licence must be checked before it is listed. This also affects how F-Droid classifies the app.

## 8. Non-functional requirements

| Area | Requirement |
|---|---|
| Platform | Android 8.0 (API 26) and above. Target the current SDK. |
| Performance | Cold start under 2 s on a mid-range 2022 phone. Quick-add opens in under 300 ms. Lists stay smooth at 60 fps with 50,000 transactions. |
| Offline | Every core feature works with airplane mode on. |
| Size | App under 30 MB without a model. Models download separately. |
| Battery | No persistent background service beyond the notification listener and WorkManager jobs. |
| Privacy | No third-party SDKs. No network at install or first run. |
| Accessibility | WCAG 2.2 AA colour contrast, TalkBack labels, 48 dp touch targets, dynamic type to 200%, and no colour-only signalling. |
| Localisation | All strings externalised. RTL support. Launch languages are an open question. |
| Reliability | Atomic writes, migration tests, and an automatic local backup before any migration. |
| Build | Reproducible. Dependencies are FOSS and licence-compatible with GPLv3. Meets F-Droid inclusion policy. |
| Testing | Unit tests for the rules engine and parsers (with a public fixture set), instrumented tests for the database and migrations, and UI tests for the critical flows. |

## 9. Key user flows

1. **First run:** open, skip or complete onboarding, land on home with safe-to-spend and a checklist.
2. **Log an expense:** tap +, type the amount, tap a category chip, done.
3. **Auto-captured transaction:** an SMS arrives, a transaction appears with a small "from SMS" tag, and the user can edit or undo it.
4. **Unrecognised alert:** it goes to the review inbox (no AI) or to the AI parser (AI on), and is learned afterwards.
5. **Set up a budget with AI:** enter income, bills and goals, then review the proposal, edit, accept.
6. **Add a savings goal:** name, target and deadline. The app shows the monthly amount and its effect on safe-to-spend.
7. **Split a dinner:** create or open a group, add the bill, choose the split, share the summary.
8. **Back up and sync:** set a passphrase, pick a folder or WebDAV target, run the first sync.

## 10. Data and conflict model (summary)

Detail is in [ARCHITECTURE](ARCHITECTURE.md). Principles:
- Money is stored as integer minor units plus a currency code. There are no floats.
- Every record has a stable UUID, a created/updated timestamp (hybrid logical clock) and a soft-delete flag.
- Sync and group merge use an **append-only operation log** merged deterministically, so two devices that see the same operations always reach the same state. Conflicting edits to the same field resolve by latest logical timestamp, and deletes win over edits.
- Split-group merges never silently change another member's entries. Conflicts surface for review.
- **Derived data is never synced.** Safe-to-spend, daily limits, adjustment history and goal projections are recomputed on each device from the synced inputs (transactions, budgets, goals, bills, settings), so two devices cannot disagree about a derived number. Accepted AI plans are synced as their resulting budget and goal settings, not as the AI output.

## 11. Success measures

Pursio has no telemetry, so success is measured by what can be observed without tracking:

- Time to log a transaction (measured in usability tests): under 5 s.
- Parser accuracy on the public fixture set: at least 95% amount, direction and date, and at least 85% merchant on supported packs.
- A reproducible F-Droid build is accepted.
- Qualitative feedback from beta testers: at least 8 of 10 testers can say how much they can spend today after one week.
- Store ratings and issue-tracker health after release.

## 12. Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| "Every country" parsing is open-ended | Auto-capture misses transactions in many regions | Generic parser, learned local rules, AI fallback, a documented pack format, a public fixture repository and a contribution guide |
| Local model is too heavy for budget phones | Poor experience, crashes | Optional download, device check, rules engine as the baseline, own-key AI as an alternative |
| AI hallucinates numbers | Wrong budgets or transactions | Structured output, rules-engine validation, labelling, undo, a confidence threshold |
| SMS and notification access feels invasive | Low trust and adoption | Opt-in, per-sender and per-app allow-lists, OTP filtering, a short buffer, the Privacy ledger |
| Android restricts background and SMS access | Auto-capture breaks on newer versions or OEM skins | Prefer the notification listener, document OEM battery settings, graceful degradation to manual entry |
| Large scope in one release | Delay, quality issues | Internal milestones, a strict definition of done, and cut-lines (section 13) |
| Sync and group-merge bugs corrupt data | Trust loss | An append-only log, deterministic merge, property tests and automatic pre-migration backups |
| Name or trademark conflict | Rebrand cost | Pre-release checks on F-Droid, Google Play and trademark registers |
| IMAP credentials handling | Security exposure | Keystore storage, app passwords only, optional, no OAuth |
| Android "restricted settings" blocks listener and SMS access for sideloaded and F-Droid installs | Auto-capture looks broken on first use | Guided setup (F-CAP-11), graceful fallback to manual entry, and verification on real devices early in M3 |
| Local model licences or F-Droid anti-feature classification | Store rejection or a surprise label | Offer only models with clear redistribution terms, check F-Droid policy before M4 |
| Reminders on Android 13 and above need the notification permission and, for exact times, an alarm permission | Missed bill reminders | Ask at the moment of first use, use inexact alarms where possible, and explain the trade-off |

## 13. Delivery plan

One public release. Internal milestones:

| # | Milestone | Contents | Exit criteria |
|---|---|---|---|
| M0 | Foundation | Repo, CI, design system, wireframes approved | Wireframes signed off |
| M1 | Core ledger | Accounts, transactions, categories, security, backup file | Daily use possible without auto features |
| M2 | Planning | Rules engine, budgets, limits, goals, bills, reports | Safe-to-spend correct on test scenarios |
| M3 | Capture | Notification and SMS parsing, review inbox, learned rules, parser packs, IMAP | Parser accuracy targets met |
| M4 | AI | Own-key provider, local model, structured budget and goal plans, AI parsing | Validator rejects all invalid outputs in tests |
| M5 | Social | Split groups, debts, P2P merge, WebDAV and Syncthing sync | Merge property tests pass |
| M6 | Release | Accessibility audit, localisation, F-Droid metadata, reproducible build, docs | Beta feedback addressed |

**Cut-lines if schedule slips** (ordered, with the first cut first): Bluetooth and Wi-Fi Direct merge (keep QR), OFX/QIF import, local-model download (keep own-key AI), receipt photos.

## 14. Open questions

0. **Seed parser packs at launch.** A pack needs real, anonymised sample messages to be trustworthy. Options: generic parser only, or generic plus one pack for a region where the maintainer can supply samples. Undecided. Does not block design.

1. Launch languages and who contributes translations.
2. Minimum spec and model family for the local model, and the download source.
3. Peer-to-peer transport for split groups: QR only, or also Bluetooth and Wi-Fi Direct.
4. ~~Optional exchange-rate fetch~~ Resolved in review: no online rates at launch (F-ACC-4).
5. Donation platforms (Liberapay, Open Collective, GitHub Sponsors).
6. Visual identity: palette, type, and the icon concept.
7. Fallback behaviour when an API key is invalid or the network drops during AI planning (proposal: use the last valid plan and say so).
8. The default notification-listener allow-list per country.

## 15. Review log

Self-review on 2026-12-16 (v0.1 to v0.2). Changes:

| Finding | Change |
|---|---|
| Safe-to-spend was ambiguous and could count income that never arrives | Precise definition, confirmed income only (F-BUD-2) |
| Auto-adjustment cap and carry-over were unclear | Spread over remaining days, cap, remainder carries, honest negative state (F-BUD-4) |
| Students paid mid-month get wrong periods | Budget period start day (F-BUD-7) |
| Multi-currency conversion was vague and implied a rates source | User-entered rate per pair, no online lookup (F-ACC-4) |
| The 5-second logging goal had no mechanism outside the app | Tile, widget and shortcut (F-TXN-6) |
| Splitting a bill would overstate the payer's own spending | Only your share counts as spending (F-SPLIT-7) |
| Cloud AI parsing could leak account numbers and names | Mandatory redaction with payload preview (F-CAP-10) |
| Android restricted settings can block listener and SMS access outside the Play Store | Guided setup and fallback (F-CAP-11), new risk row |
| Derived numbers could diverge between synced devices | Derived data is never synced (section 10) |
| Local model needs arm64 and clear licences | Added to section 7.3 and the risk table |
| AI autonomy was unspecified | Decided: approve the first plan, then bounded auto-maintenance |
| Reminders on newer Android need permissions | New risk row |

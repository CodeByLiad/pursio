# Build status

Updated 2026-12-17. Version 0.3.1.

## Build it

Needs JDK 17 and the Android SDK (platform 35, build-tools 35). Then:

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

## Done

| Area | State |
|---|---|
| Project | Kotlin 2.0, Compose, Material 3, Room, SQLCipher, minSdk 26, no Google services |
| Data | Encrypted database (key wrapped by Android Keystore), accounts, categories, transactions, budgets, goals, bills, debts, review queue, daily limit snapshots |
| Rules engine | Safe-to-spend, pace, 20% daily change cap, exact allocation, goal monthly amount. Unit tested |
| Home | Day Bars chart with scale and ideal line, status, "limit lowered" note, review banner, recent list, view as table |
| Navigation | Floating bento nav, one "+" action, draggable AI button that snaps to the screen edges |
| Screens | Plan (budget, categories, goals), Bills, More hub, Accounts, Transactions (search, swipe delete with undo), Add transaction, Reports, Debts, Review, Settings, Privacy, Support |
| Onboarding | Four steps, Skip on every step, optional sample data |
| Security | PIN (PBKDF2) and biometric lock, auto-lock delay, API key stored encrypted, backups off |
| AI | Setup with your own OpenAI-compatible key, chat that sends only an aggregate plan summary, rules-only fallback |
| Themes | Three light and three dark themes, system or manual mode |
| Data portability | CSV export and import, sample data, erase everything |
| Icon | Day Bars adaptive icon with monochrome layer |

## Not done yet

- Auto-capture from notifications, SMS and IMAP email, and the parsing pipeline with parser packs
- Local AI models (llama.cpp) and model download
- Split expenses and shared groups
- Sync (WebDAV and folder) and encrypted backups
- Recurring transactions, reminders and WorkManager jobs
- Currency conversion across accounts
- Bundled fonts (the app uses the system font for now)
- Translations, TalkBack pass, font-scale 200% pass, instrumented tests
- Release signing, reproducible build check, F-Droid metadata

## Known gaps

- Verified by unit tests and by running the debug APK on an Android 15 (API 35) x86_64 emulator: onboarding, sample data, Home in light and dark, Plan, Bills, More, add-transaction (saved and shown on Home), AI setup, and dragging the AI button to an edge. No physical device yet, and no TalkBack, large-font or low-end-phone checks.
- Local development setup: JDK 17, Android SDK at `%LOCALAPPDATA%\Android\Sdk` (platform 35, build-tools 35), an AVD named `pursio`.

## Added since the first build (verified on an Android 15 emulator unless noted)

| Area | State |
|---|---|
| Auto-capture | SMS and notification capture verified end to end (spend, salary added; OTP and chat ignored). Conservative parser with unit tests |
| Edit, transfers | Edit any transaction; transfers between accounts with From/To dropdowns that exclude each other |
| Repeating and reminders | Monthly repeats (idempotent, catches up missed months); daily worker; bill reminder notice seen firing (room rent, internet, gym) |
| Split expenses | Groups, equal/exact/percent/shares, settle up, share summary. Only your share counts as spending. 5 unit tests |
| Encrypted backup | AES-256-GCM, PBKDF2 key from your password. Save and restore round trip verified, wrong password rejected |
| Colour rule | Money out is red, money in is green in every theme |
| Release build | `assembleRelease` (R8) succeeds, unsigned. Not installed or tested |

## Not done or not verified

- No physical device, TalkBack or large-font pass. No instrumented tests.
- Local AI (llama.cpp), email capture, sync, translations, currency conversion and parser packs are not built.
- Release signing key and F-Droid submission are for the maintainer to do.

## Security and bug pass (verified on the emulator unless noted)

- PIN lock: 5 wrong tries lock for 30 s, doubling to 15 min. App content is hidden from screenshots and recents while the lock is on.
- AI: API key field is masked; the service address must be https; wiping data also clears the key.
- Restore runs in one transaction. CSV export neutralises spreadsheet formulas and CSV import validates every row.
- Fixed from review: editing a transfer now updates both halves; Plan always shows the current month; amount parsing no longer truncates European formats or misreads "credit card" and "payment received".
- In-app Privacy policy screen, linked from Settings.

Known and accepted: the PIN is a screen gate, not the database key; a spoofed SMS or notification could add a fake item (it shows in review or Recent); the notification listener sees all apps' notifications but keeps only payment-like text; turning app lock off needs no PIN.

Also fixed: typed input and the lock state survive rotation, the date picker uses the local day in every time zone, Home refreshes when the app returns on a new day, CSV import reads multi-line notes and skips rows already present.

Still open: the PIN is a screen gate, not the database key (by design for now); transfers and split rows are not part of CSV import.

## Unlock and SMS (17 December)

- Unlock can use fingerprint, face (including phones that class it as weak) or the phone's own screen lock PIN, pattern or password (Android 11 and later); the Pursio PIN always works. Prompt seen on the emulator with a device PIN set; fingerprint and face not tested on hardware.
- SMS capture re-tested: a card-charge SMS was added. Settings now shows the last SMS and last notification result, a hint for Android's "restricted settings" block on side-loaded apps, and a box to try a bank message.

## Full feature test of the signed 0.1.0 APK (17 December)

Driven by hand on an Android 15 emulator, plus install, launch and a Home tour on a Pixel 10 Pro (Android 17).

| Area | Result |
|---|---|
| Onboarding (each step, Skip, sample data, empty Home) | Pass |
| Plan: approve, category limit set and removed, goals add/edit/add money/delete | Pass (goal "Add" button guard fixed) |
| Bills: add, validate day, edit, mark paid, delete | Pass |
| Accounts, second currency, totals per currency | Pass |
| Transactions: add, edit, search, delete from edit screen, transfer | Pass; fixed cross-currency transfers, hidden delete, "Bank -> ?" row |
| Split: equal, percent, shares, settle, delete, share text | Pass |
| Debts, Needs review (accept, ignore, all categories), Reports, Repeating (empty) | Pass |
| AI: rules-only chat; own key with unreachable https service shows an error; http rejected; key masked | Pass |
| Settings: themes, sample data load/remove, message tester, erase dialog | Pass |
| SMS capture, notification capture, bill reminder, PIN lockout, backup restore | Pass (earlier runs) |

Not tested: AI chat against a real model (needs a user key), local AI (not built), fingerprint or face on hardware, CSV import and export through the file picker, instrumented tests, TalkBack.


## 0.2.0 (17 December 2026)

Driven by hand on an Android 15 emulator (x86_64 build, upgrade over 0.1.0 data so the 3 to 4 database migration ran). The Pixel 10 Pro was not touched for this release.

| Area | Result |
|---|---|
| Upgrade over 0.1.0 data (Room 3 to 4) | Pass, data kept |
| Fixed top bar on every tab; Settings icon; profile name shows on Home | Pass |
| + button: Home adds a transaction, Plan a goal, Bills a bill, Repeating an item, Debts a debt | Pass |
| Add transaction with a new category created mid-form (form state kept) | Pass |
| New goal (live monthly figure), new bill (day grid) | Pass |
| Debt: add, record payment, progress, remove payment | Pass |
| Needs review spacing | Pass (checked visually) |
| AI setup: provider list, key link text, Claude defaults | Pass (link not opened) |
| Chat: saved, reopened, New chat, history, search | Pass (with the on-phone model) |
| On-phone model: 546 MB download, resume path, SHA-256 check, load, answer | Pass on the emulator, slow in software emulation |

Not tested: repeating-item edit and delete, category edit and delete, account edit and archive, chat delete, in-chat search, a real provider key (OpenAI, Gemini, Claude), the on-phone model on a real phone, the 1.6 GB model, backup restore of the new tables, fingerprint or face, TalkBack.

Known gaps: Mark paid and Accept review always use the first account; the Split screen cannot edit an expense, rename a group or remove a member; auto-capture only matches the built-in categories; reminders cover bills only; recording a debt payment does not create an account transaction.

The on-phone model runtime (MediaPipe tasks-genai) is a prebuilt binary, which F-Droid may not accept. GitHub and IzzyOnDroid releases are not affected.

## 0.2.1 (17 December 2026)

Driven on the Pixel 10 Pro (arm64 build), no emulator.

| Area | Result |
|---|---|
| Gemini chat | Reproduced a 60 second hang. Cause: Gemini answered 503 "high demand" for the chosen model, and the old app waited. Now retries, explains, and has Test connection. Provider's model list loads |
| On-phone model (Qwen 2.5 Small, 547 MB) | Downloaded and checksum-verified on the phone, loaded, answered in about 6 seconds. Quality is poor: it invented figures when no budget existed, so the app now answers budget questions from the rules and refuses to guess without a budget |
| Navigation | 1,002 frames over tab hops and screen pushes, 1.0 percent janky, 99th percentile 16 ms. Headings share the same position and height on every screen |
| Transaction time | Shown on Home, lists and Needs review |
| Duplicate captures | Four copies of one payment (SMS and notification, spanning 3 hours) were found as one group |
| Blocklist | Unit-tested for Telegram and crypto apps and words; not seen with a real notification |

Also tested on the phone: the model picker sheet (lists small models first, saved gemini-3.1-flash-lite after a check, Test connection answered in 1.7 s), chat rename and delete from History, search across chats, category create, edit and delete.

Bug found by that testing and fixed: Save and open chat overwrote the stored API key with an empty one when the key field was left blank. It now keeps the stored key.

Not tested: Apply cards with a real Gemini reply (the key had to be re-entered by the owner), the Duplicate captures screen with real groups, the Blocklist on a live notification, account and repeating-item edit or delete, backup restore of the new tables. The phone was in use during testing, so some steps were stopped.

### Round 2 changes (17 December 2026)

Settings is now a short list. Profile, Theme, Pursio AI, Auto-capture, Bill reminders, Privacy policy and Your data open their own screens; the auto-adjust switch and App lock sit inline. Four new themes (Orange, Red, Purple, Pink), each in light and dark. The status bar icons now follow the app's theme. The model list is a plain panel that no longer closes on an upward scroll. Bill reminders take a custom number of days (0 to 30) and a time of day. Buttons such as Review duplicate captures have a tinted fill. The bottom tabs lose the oval behind the icon. Two-line text stacks get a 4 dp gap and the type scale uses 4 dp line heights.

Checked on the phone by reading screen text and element bounds (screenshots are black here): the Settings list, Theme screen, Bill reminders options, and the gap between a transaction's name and its subtitle (4 dp). Not checked visually: colours of the four new themes, the AI setup layout, the Auto-capture layout and the custom day dialog.


## 0.3.0 test notes (2026-12-17)

New: Settings > Currency, Instalment plans (EMI, DPS, FDR), Net worth with your own rates, Room schema 5 (new InstalmentE table, included in backup and erase).

Checked on a Pixel 10 Pro (release build): Home, Plan, Bills, More, Accounts, Transactions, Needs review, Reports, Categories, Split, AI setup, Settings and Currency open without errors and no crash in the log; sample data loads; adding an EMI, marking a month paid (adds the expense) and net worth (accounts minus what is left on EMIs, checked by hand) are correct; switching to USD flags accounts without a rate and switching back works; the amount field now accepts only digits, comma and dot; the Home figure no longer wraps. Unit tests pass, including the plan and exchange-rate maths.

Follow-up checks, same day, on an Android 15 emulator with made-up data only: DPS and FDR plans and their maturity estimates (checked by hand: 50 a month at 7% for a year gives about 623.24, 2,000 at 8% quarterly for a year gives 2,164.86); typing an exchange rate (200 EUR at 1.10 gave 220 USD and the total updated); SMS capture (three look-alike messages merged into one entry; two copies 90 minutes apart appeared on the Duplicates screen and keeping one removed the other); all seven themes in light and dark are legible on Home; a plan survives a backup round trip (unit test); upgrading the phone from the 0.2.1 database to schema 5 kept all data. Fixed on the way: "spend" was not recognised as a payment word, and the in-app privacy text did not mention plans, rates or the profile picture.

Still not checked: the AI Apply cards against a live provider reply (no key was used; the parsing and rule checks are covered by unit tests), a full encrypted backup file restore through the file picker, and TalkBack.

0.3.1 adds a second build edition, "foss", without the on-device model runtime (the full edition is unchanged). Checked: both build and pass the unit tests, the foss APK contains no MediaPipe code (8 MB against 35 MB), it installs and opens on the emulator, and its AI setup screen shows no on-device card. The full edition APKs are on the release; the foss edition is what F-Droid builds.

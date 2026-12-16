# Build status

Updated 2026-12-17. Version 0.1.0 (debug build only).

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

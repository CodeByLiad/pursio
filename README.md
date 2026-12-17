# Pursio

**Pursio by Jinatra**: a free, open-source personal finance manager for Android. Built for students and everyday people. Private by default, works fully offline, and uses AI only if you choose to turn it on.

Pursio tells you one thing every day: **how much you can spend today.** Set a monthly budget and it spreads the money over the days left, then adjusts as you spend.

<p align="center">
  <img src="docs/screenshots/s01-home.png" width="23%" alt="Home: you can spend today, daily chart, recent transactions">
  <img src="docs/screenshots/s02-plan.png" width="23%" alt="Plan: monthly budget, category limits, goals">
  <img src="docs/screenshots/s04-add.png" width="23%" alt="Add transaction">
  <img src="docs/screenshots/s09-split.png" width="23%" alt="Split expenses with a group">
</p>

> **Status: early release (0.3.0).** The core app is built and has been used and tested on a Pixel 10 Pro (Android 16) as well as an Android 15 emulator. Some planned features are not built yet, listed under [What is not built yet](#what-is-not-built-yet). The screenshots use made-up sample data and predate 0.3.0: the new Home top bar, Currency, Instalment plans and Net worth screens are not in them yet.

## Features

- **Safe to spend today.** One number, a daily chart and your ideal pace.
- **Budget and goals.** Monthly budget, optional category limits, several savings goals with a monthly target.
- **Accounts and currencies.** Cash, bank, card and wallet accounts in any currency, with real currency signs (৳, $, €, ₹). Change your main currency in Settings. Transfers work between accounts in the same currency.
- **Net worth.** All accounts in one total. For other currencies you type your own exchange rate; Pursio never looks rates up.
- **Instalment plans.** Track an EMI or loan (what is left to pay), a DPS (monthly deposits) or an FDR (one deposit), with progress and an estimated maturity value. Marking an EMI paid adds the expense. Estimates only: check your bank's sheet.
- **Profile.** Your name and an optional profile picture, with a greeting on Home. The picture stays on the phone.
- **Bills, repeating items and debts.** One Bills tab with three parts: bills with reminders, repeating items (rent, subscriptions, salary) and debts and loans with payments and progress. The + button follows the tab you are on.
- **Categories you control.** Add, rename, recolour, pick an icon, or delete (existing transactions become Uncategorised).
- **Split expenses.** Groups of friends or flatmates. Split equally, by exact amounts, percent or shares, then settle up. Only your own share counts as your spending. Everything stays on your phone.
- **Auto-capture (optional).** Reads payment SMS and notifications on the phone. Confident matches are added, the rest wait in a review queue. OTPs and chat messages are ignored. Settings shows what was received and lets you test a message.
- **Reports.** Spending and income by month and category.
- **Your data.** Encrypted backup file, CSV export and import, erase everything.
- **Lock.** Your own PIN with lockout after wrong tries, plus fingerprint, face or the phone's screen lock. Screenshots are blocked while the lock is on.
- **Themes.** Porcelain, Matcha, Lagoon, Orange, Red, Purple and Pink, each in light and dark, or follow the phone.
- **Optional AI helper.** Pick a provider (OpenAI, Gemini, Claude, OpenRouter, Groq, Mistral, DeepSeek or any OpenAI-compatible service), follow the link to get a key and paste it. It receives a short summary of plan figures, never your transactions. Chats are saved on the phone with history, search and a New chat button. Or download a small model (Qwen 2.5, Apache-2.0) and run it fully on the phone. Without either, a built-in rules mode answers.

## Screenshots

| | | | |
|---|---|---|---|
| ![Bills](docs/screenshots/s03-bills.png) | ![Reports](docs/screenshots/s06-reports.png) | ![Needs review](docs/screenshots/s07-review.png) | ![More](docs/screenshots/s05-more.png) |
| ![Debts](docs/screenshots/s10-debts.png) | ![AI setup](docs/screenshots/s08-ai-setup.png) | ![Settings](docs/screenshots/s12-settings.png) | ![Privacy policy](docs/screenshots/s11-privacy.png) |
| ![Local AI](docs/screenshots/s17-local-ai.png) | ![Chat history](docs/screenshots/s18-chat-history.png) | ![New category](docs/screenshots/s19-new-category.png) | |
| ![Dark home](docs/screenshots/s13-home-dark.png) | ![Dark plan](docs/screenshots/s14-plan-dark.png) | ![Matcha dark](docs/screenshots/s15-home-matcha-dark.png) | ![Lagoon](docs/screenshots/s16-home-lagoon.png) |

## Install

1. Download the APK for your phone from the [Releases](../../releases) page: `pursio-0.2.0-arm64-v8a.apk` for nearly every phone made since 2017, `armeabi-v7a` for older 32-bit phones, `x86_64` for emulators and Chromebooks.
2. Open it on your phone and allow installs from your browser or file manager when asked.
3. On first launch choose **Explore with sample data first** to try it with made-up numbers. **Settings → Your data → Remove sample data** clears it.

Requires Android 8.0 (API 26) or newer. Verify the download against `SHA256SUMS` in the release.

If SMS or notification capture will not turn on for an app installed from a file, Android may be blocking it: open **App info → ⋮ → Allow restricted settings**, then try again.

## Privacy

No account, no server of ours, no ads, no analytics, no Google Play Services. The database is encrypted on the device. SMS and notification reading are off until you turn them on. With AI off the app makes no network requests. Read the full policy in the app (**Settings → Privacy and lock → Privacy policy**) or in [docs/PRIVACY.md](docs/PRIVACY.md).

## Build from source

Requires JDK 17 and the Android SDK (platform 35, build-tools 35).

```
./gradlew :app:testDebugUnitTest :app:assembleDebug      # debug build and unit tests
./gradlew :app:assembleRelease                           # release build (unsigned unless keystore.properties exists)
```

To sign your own release, create `keystore.properties` in the repository root (it is git-ignored):

```
storeFile=/path/to/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Stack: Kotlin, Jetpack Compose and Material 3, Room on SQLCipher, WorkManager, AndroidX Biometric. Manual dependency injection, one `app` module. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## What is not built yet

- The on-phone AI model (Qwen 2.5 0.5B) was run on a Pixel 10 Pro and answered in about 6 seconds; quality is basic. Gemini chat works; the one-tap Apply cards for AI suggestions have not been tried against a live reply.
- Email (IMAP) capture, sync through WebDAV or a folder, automatic currency conversion, translations, community parser packs.
- Per-app and per-sender allow-lists for capture.
- Tested on one phone and one emulator only. No TalkBack pass, no instrumented tests.

Full list and test notes: [docs/STATUS.md](docs/STATUS.md).

## Releases and app stores

Release builds are signed with the maintainer's key. Store listing text and screenshots live in [fastlane/metadata](fastlane/metadata/android/en-US) and are read by F-Droid and IzzyOnDroid. How the app gets listed is in [docs/PUBLISHING.md](docs/PUBLISHING.md).

## Repository layout

```
app/                Android app
docs/               PRD, decisions, research, architecture, privacy, status, publishing, screenshots
design/             Wireframes and logo sources
fastlane/metadata/  Store listing text, icon and screenshots
PRODUCT.md, DESIGN.md   Product and design context
CONTRIBUTING.md     Ground rules for contributors
LICENSE             GNU GPL v3
```

## Support the project

Pursio is free. If it helps you, donations are welcome. Links will be added before the first public release.

## License

Copyright (C) Jinatra. Licensed under the [GNU General Public License v3.0](LICENSE).

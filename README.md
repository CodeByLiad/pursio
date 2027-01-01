# Pursio

**Pursio by Aevonex**: a free, open-source personal finance manager for Android. Built for students and everyday people. Private by default, works fully offline, and uses AI only if you choose to turn it on.

Pursio tells you one thing every day: **how much you can spend today.** Set a monthly budget and it spreads the money over the days left, then adjusts as you spend.

<p align="center">
  <img src="docs/screenshots/home.png" width="23%" alt="Home: what is left today, the things that are due around it">
  <img src="docs/screenshots/add.png" width="23%" alt="Money in, money out and moves in one sheet">
  <img src="docs/screenshots/due.png" width="23%" alt="All due: bills, EMIs and debts">
  <img src="docs/screenshots/home-dark.png" width="23%" alt="Home in dark mode">
</p>

> **Status: early release (0.10.0).** The core app is built and has been used and tested on a Pixel 10 Pro (Android 16) as well as an Android 15 emulator. Some planned features are not built yet, listed under [What is not built yet](#what-is-not-built-yet). The screenshots use made-up numbers.

## Features

- **Safe to spend today.** Home shows what is left today in the middle, with every due bill, EMI and debt circling it. Tap the middle to add an expense, income or transfer; type a tag and Pursio suggests yours. Bills and EMIs are set aside, so paying them does not lower today's amount. Tap the amount to see how it is worked out. Add an entry straight from the home screen with the widget or by long-pressing the app icon.
- **Budget and goals.** Monthly budget that can start on your salary day, optional category limits, several savings goals with a monthly target.
- **Accounts and currencies.** Cash, bank, card and wallet accounts in any currency, with real currency signs (৳, $, €, ₹). Change your main currency in Settings. Transfers work between accounts in the same currency.
- **Net worth.** Accounts, deposits, goals and debts in one total, with your account balances month by month. For other currencies you type your own exchange rate; Pursio never looks rates up.
- **Instalment plans.** Track an EMI or loan (what is left to pay), a DPS (monthly deposits) or an FDR (one deposit), with progress and an estimated maturity value. Marking an EMI paid adds the expense. Estimates only: check your bank's sheet.
- **Profile.** Your name and an optional profile picture, with a greeting on Home. The picture stays on the phone.
- **Bills, repeating items and debts.** One Bills tab with three parts: bills with reminders, repeating items (rent, subscriptions, salary) and debts and loans with payments and progress. The + button follows the tab you are on.
- **Categories you control.** Add, rename, recolour, pick an icon, or delete (existing transactions become Uncategorised).
- **Split expenses.** Groups of friends or flatmates. Split equally, by exact amounts, percent or shares, then settle up. Only your own share counts as your spending. Everything stays on your phone.
- **Auto-capture (optional).** Reads payment SMS and notifications on the phone. Confident matches are added, the rest wait in a review queue. OTPs and chat messages are ignored. Settings shows what was received and lets you test a message.
- **Reports.** Spending and income by month and category, compared with the month before.
- **Your data.** Encrypted backup file, CSV export and import, erase everything.
- **Lock.** Your own PIN with lockout after wrong tries, plus fingerprint, face or the phone's screen lock. Screenshots are blocked while the lock is on.
- **Themes.** Fifteen colour themes, from Royal blue and Candy red to Forest and Graphite, each in light and dark, or follow the phone. Text is set in Roundo (SIL Open Font License).
- **Optional AI helper.** Pick a provider (OpenAI, Gemini, Claude, OpenRouter, Groq, Mistral, DeepSeek or any OpenAI-compatible service), follow the link to get a key and paste it. It can set up and change things in the app (currency, accounts, entries, budgets, bills, EMIs, goals, debts, splits); you approve each one, and the app does the sums. It can also read a photo of a receipt and turn it into expenses. It receives a summary of your plan with the names you gave things, and a receipt photo only when you add one; never your transactions. Chats are saved on the phone with history, search and a New chat button. Or download a small model (Qwen 2.5, Apache-2.0) and run it fully on the phone. Without either, a built-in rules mode answers.

## Screenshots

| | | | |
|---|---|---|---|
| ![Transactions](docs/screenshots/transactions.png) | ![Budget](docs/screenshots/budget.png) | ![Reports](docs/screenshots/reports.png) | ![Themes](docs/screenshots/theme.png) |

## Install

1. Download the APK for your phone from the [Releases](../../releases) page: `pursio-0.10.0-arm64-v8a.apk` for nearly every phone made since 2017, `armeabi-v7a` for older 32-bit phones, `x86_64` for emulators and Chromebooks.
2. Open it on your phone and allow installs from your browser or file manager when asked.

Requires Android 8.0 (API 26) or newer. Verify the download against `SHA256SUMS-0.10.0` in the release.

To get updates automatically, add `https://github.com/CodeByLiad/pursio` to [Obtainium](https://obtainium.imranr.dev/), or [open it in Obtainium directly](obtainium://add/https://github.com/CodeByLiad/pursio) on a phone that has it. Obtainium may ask which APK to follow: pick the one for your phone (`arm64-v8a` for nearly every modern phone). You can also add the Aevonex F-Droid repository to F-Droid, Droid-ify or Neo Store: `https://codebyliad.github.io/pursio/repo?fingerprint=67245396E5427B8BFDE6A222A71883F03FBF22BEC1789B2F6BC523562A8DB662` (the fingerprint is the repository's signing key, so check it matches). Apps from this repository are the same APKs as the GitHub release. A listing in the main F-Droid repository has been requested but is not live yet.

If SMS or notification capture will not turn on for an app installed from a file, Android may be blocking it: open **App info → ⋮ → Allow restricted settings**, then try again.

## Support

Pursio is free and has no ads. If it helps you, you can donate with crypto on **BNB Smart Chain (BEP-20)** only (BNB, or USDT on that network): `0xbfdbd0ff6d0f756495ad87dfb34882d3b371229c`. The same address and a copy button are in the app under More, Support Pursio. You can also support Aevonex on Patreon: [patreon.com/aevonex](https://www.patreon.com/aevonex).

## How it is made

Pursio was built with AI assistance (Claude Code), directed and reviewed by the maintainer. The optional AI chat is separate: it only runs if you add your own provider key or download an on-device model.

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

Copyright (C) Aevonex. Licensed under the [GNU General Public License v3.0](LICENSE).

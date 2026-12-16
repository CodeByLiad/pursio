# Pursio

**Pursio by Jinatra**: a free, open-source personal finance manager for Android. Built for students and everyday people. Private by default, works fully offline, and uses AI only if you choose to turn it on.

> **Status:** Early development (0.1.0). The app builds and runs: Home with the safe-to-spend number, plan and goals, bills, accounts, reports, app lock, optional AI with your own key. Not yet built: automatic capture from notifications, SMS and email, split expenses, sync, local AI models and parser packs. See [docs/STATUS.md](docs/STATUS.md).

## What Pursio is

- **Track** income and expenses across multiple accounts (cash, bank, wallet, card).
- **Budget** with a rules engine that sets daily and monthly spending limits and adjusts them automatically as you spend.
- **Save** toward several goals at once, each with its own target and progress.
- **Split** expenses with friends and roommates, and keep a ledger of who owes whom.
- **Remember** recurring bills and get reminders before they are due.
- **See** where your money goes with reports and charts.
- **Auto-log** transactions from bank SMS and notifications, with optional IMAP email import.
- **Optional AI** that proposes budgets and savings plans, using your own API key or a model downloaded to your phone.

## Principles

| Principle | What it means |
|---|---|
| Offline-first | All data lives on your phone. No account, no Pursio server. |
| Private | No analytics, ad or tracking SDKs. No Google Play Services. Data is encrypted on device. |
| FOSS | GPLv3. Built from source for F-Droid and other FOSS stores. |
| AI is optional | The rules engine works on any phone. AI proposes, the rules engine validates and enforces. |
| You choose sync | Optional sync through your own WebDAV/Nextcloud/Syncthing folder, or manual encrypted backups. |
| Global | You pick your country and currency. Parsers are pluggable, and community packs can add regions. |

## Tech stack (decided)

- Native Android: Kotlin and Jetpack Compose
- Local database: Room on SQLCipher (encrypted)
- On-device AI: llama.cpp via JNI (optional download)
- Cloud AI: bring-your-own API key (optional)
- Distribution: F-Droid and other FOSS stores

## Repository layout

```
docs/
  PRD.md            Product requirements
  DECISIONS.md      Decisions from the discovery interview
  RESEARCH.md       UI research (Mobbin)
  ARCHITECTURE.md   Technical design
  DESIGN-BRIEF.md   Screen inventory for the wireframes
  PRIVACY.md        Privacy statement (draft)
design/wireframes/  Low-fidelity wireframes (open index.html in a browser)
PRODUCT.md          Product context for design tooling
CONTRIBUTING.md     Ground rules for contributors
LICENSE             GNU GPL v3
README.md           This file
```

More folders (`app/`, `design/`) will be added as the project grows.

## Roadmap

Pursio ships as one complete release rather than a stripped-down v1. Internally the work is staged:

1. Research and PRD
2. UI wireframes (approved before any code)
3. Core: accounts, transactions, categories, security
4. Budgets, goals, recurring bills, reports
5. Auto-capture: SMS, notifications, optional IMAP
6. AI layer: bring-your-own key and local model
7. Split expenses and sync
8. Polish, accessibility, F-Droid release

## Support the project

Pursio is free. If it helps you, donations are welcome. Links will be added before the first release.

## License

Copyright (C) Jinatra. Licensed under the [GNU General Public License v3.0](LICENSE).

# Product decisions

Decisions made during the discovery interview, 2026-12-16. Each one can be revisited, but changes should be recorded here.

## Identity

| Topic | Decision |
|---|---|
| Name | **Pursio** (*Pursio by Aevonex*) |
| Positioning | A consumer personal-finance app for everyday people and students. Aevonex is the publisher brand, not the user. |
| Name check | No finance product found named Pursio on the web, the iOS App Store or GitHub. F-Droid, Google Play and trademark registers still need a manual check before release. |
| Rejected names | Coinly (Koinly and two existing apps), Pocketly, Budgio, Cashio, Pursely, Coinio (existing finance apps or repos). |

## Distribution and licensing

| Topic | Decision |
|---|---|
| Stores | FOSS stores (F-Droid and similar). Not the Play Store at launch. |
| License | GPLv3 |
| Monetization | Free, donations only. No ads, no paid tier. |
| Build constraints | No Google Play Services, Firebase or proprietary SDKs. Reproducible builds from source. |
| Repo | Private at creation. Make it public before FOSS store submission. |

## Platform and stack

| Topic | Decision |
|---|---|
| Platform | Android only |
| Stack | Native Kotlin with Jetpack Compose |
| Release approach | One complete release, no public v1. Work is staged internally in milestones. |

## Data, privacy and security

| Topic | Decision |
|---|---|
| Storage | Offline-first, on the device |
| Sync | Optional, through a user-chosen WebDAV/Nextcloud/Syncthing folder. No Pursio server. |
| Security | App lock (PIN or biometric) plus an encrypted database, encrypted backups, and screenshots blocked on sensitive screens. |

## Features in the complete release

| Feature | Notes |
|---|---|
| Income and expense tracking | Categories, search, edit and delete |
| Multiple accounts | Cash, bank, wallet, card, with transfers between them |
| Budgets and alerts | Monthly and daily limits |
| Automatic budget limits | A rules engine sets daily and monthly limits and auto-adjusts them as the user spends |
| Savings goals | Multiple goals for different purposes |
| Recurring and bill reminders | Rent, subscriptions, due dates |
| Split and shared expenses | Local-only splitting with shareable summaries (primary), plus a peer-to-peer option (QR, Bluetooth or Wi-Fi Direct) |
| Debts and loans | Money lent and borrowed |
| Reports and charts | Trends, category breakdowns, net worth |
| Import and export | CSV and bank statements |
| Auto-logging | Bank SMS and notifications by default. IMAP email is optional. |
| Onboarding | First-run screens with a Skip button. The user picks country and currency. |

## AI design

| Topic | Decision |
|---|---|
| Architecture | **Rules engine core plus optional AI.** The AI proposes budgets, limits, goal allocations and adjustments as structured output. The rules engine validates and enforces them (for example, limits must fit within income, and goals keep minimum contributions). |
| No AI configured | The rules engine builds a simpler budget by itself. Every feature still works. |
| AI sources | The user's own API key, or a local model downloaded from inside the app. |
| Low-end phones | The local model is optional. Low-RAM devices are warned, and the rules engine remains the baseline. |
| AI scope | Budget generation, savings plans for multiple goals, daily and monthly spending limits, auto-adjustment, and parsing of unrecognized alerts. |

## Auto-logging design

| Topic | Decision |
|---|---|
| Sources | SMS and notification listener by default. Optional IMAP with an app password. |
| Regions | Every country. The user chooses their country. The app ships a generic parser plus pluggable community parser packs. |
| Unparsed alert (AI off) | Goes to a "Needs review" inbox. When the user confirms or fixes it, the app learns that sender's format as a local rule. |
| Unparsed alert (AI on) | Goes straight to the AI parser, skipping the review inbox. |
| AI safeguard | The result is auto-logged and tagged **AI-parsed** with Undo/Edit. Low-confidence results still go to the review inbox. |

## Open questions

- Exact fallback behavior of the budget AI when an API key is invalid or the network is down.
- Which local model families and sizes to offer, and the minimum device spec.
- Peer-to-peer split protocol (QR only, or Bluetooth and Wi-Fi Direct too).
- Languages and localization for launch.
- Domain, donation platform, and the final F-Droid and Play name checks.

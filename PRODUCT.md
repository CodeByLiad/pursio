# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Native Kotlin with Jetpack Compose and Material 3 (confirmed by the user). The wireframe step is a static HTML artifact for review only; it is not the app.

## Users

Students and everyday people, mainly. Irregular allowance or part-time income, mid-range or budget Android phones, often shared housing. Secondary: early-career earners and privacy-minded F-Droid users. They want to know what they can safely spend today without doing much data entry.

## Product Purpose

Pursio is a free, open-source personal finance manager for Android. It tracks income and expenses, sets daily and monthly spending limits automatically, plans multiple savings goals, tracks bills and split expenses, and can log transactions automatically from bank SMS and notifications. An optional AI layer (the user's own API key, or a model downloaded to the device) proposes budgets and plans. Success means a user can say how much they can spend today after a week of use.

## Positioning

Offline-first and private by design: no account, no server, no tracking, encrypted on-device data, optional user-chosen sync. A rules engine works on any phone. AI is optional and only proposes, while the rules engine validates and enforces. Works in any country through a generic parser plus community parser packs.

## Operating Context

Phone, one-handed, in short moments (after a purchase, at a till, checking before spending). Often offline or on weak data. Distributed through F-Droid and other FOSS stores, built from source. Funded by donations only.

## Capabilities and Constraints

- Accounts, transactions, categories, multiple accounts and currencies (user-entered rates, no online lookup).
- Budgets, safe-to-spend, daily and monthly limits with explained auto-adjustment.
- Savings goals (multiple), recurring bills and reminders, split expenses (local-first, optional peer-to-peer merge), debts and loans, reports and charts, CSV import and export.
- Auto-capture from notifications (default), SMS (optional) and IMAP email (optional), with a review inbox and learned rules.
- Optional AI: own API key or local model. AI output is labelled and undoable.
- App lock plus encrypted database. No Google Play Services, Firebase, analytics or ad SDKs. GPLv3.
- Android only, minimum API 26. One complete release, no public v1.
- First-run onboarding must have a Skip control on every step.
- Undecided: launch languages, local model choice, seed parser packs, visual identity.

## Brand Commitments

Name: Pursio, published as "Pursio by Aevonex". Aevonex is the publisher brand. The icon concept is a minimal rounded purse or pouch. No other visual commitments have been made. The name carries no regional or cultural reference.

## Evidence on Hand

[docs/PRD.md](docs/PRD.md), [docs/DECISIONS.md](docs/DECISIONS.md), [docs/RESEARCH.md](docs/RESEARCH.md) (Mobbin iOS references, no Android library exists there), [docs/DESIGN-BRIEF.md](docs/DESIGN-BRIEF.md). There are no customers, testimonials, screenshots or usage data yet, and none should be invented.

## Product Principles

1. Answer "how much can I spend today?" before anything else.
2. Every automatic action is visible, explained and reversible.
3. Private and offline by default. Nothing leaves the device unless the user turns a feature on.
4. The rules engine is the baseline. AI proposes, the user approves, the rules engine enforces.
5. Calm, not guilt-driven. No streak pressure, nagging or dark patterns.

## Accessibility & Inclusion

WCAG 2.2 AA contrast, TalkBack labels, 48 dp touch targets, text scaling to 200%, no colour-only status, and a table alternative for every chart. Right-to-left layouts and many languages must be supported. Users may be as young as 17 and on low-end phones.

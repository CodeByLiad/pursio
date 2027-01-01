# Pursio: Privacy statement (draft)

Draft 0.3, 2027-01-01. The in-app Privacy policy (Settings, Privacy and lock) is the authoritative text for the current build; this file also lists planned features, marked below.

## The short version

Pursio keeps your financial data **on your phone**. Aevonex has no server, no accounts and no analytics for Pursio, so Aevonex cannot see your data.

## What Pursio stores

- Your accounts, transactions, budgets, goals, bills, groups, debts and debt payments, repeating items, instalment plans, AI chats and optional profile name, in an encrypted database on your device.
- Your exchange rates (if you enter any) and your optional profile picture, a small file in the app's private storage. Neither leaves the phone.
- If you turn on auto-capture: short-lived copies of bank messages for review and undo (7 days by default, adjustable), and rules the app learned from your corrections.

## What Pursio reads, and only if you allow it

| Permission | Why | Control |
|---|---|---|
| Notification access | Reads payment-like notifications from all apps, keeps only those that look like transactions | Off by default. Per-app allow-list is planned. |
| SMS | Reads bank messages | Off by default. OTPs and chat-style messages are ignored. Per-sender allow-list is planned. |
| Email (IMAP) | Planned, not built yet | n/a |
| Notifications | Bill and budget reminders | Optional |

## What leaves your device, and only if you turn it on

| Feature | What is sent | To whom |
|---|---|---|
| Own-key AI | When you chat: the names and amounts of your accounts, tags, bills, EMIs, goals, debts and split groups, recent chat and your question. A receipt photo, only when you add one. Never your transaction list or payment messages | The AI provider you chose |
| On-phone AI model download (only when you tap Download) | A plain file request, nothing about you | huggingface.co, where the model is hosted |
| Sync | Planned, not built yet | n/a |
| IMAP | Planned, not built yet | n/a |

With everything off, the app makes **no network requests**. A Privacy ledger listing every request is planned.

## What Pursio never does

- No advertising, tracking or analytics SDKs.
- No sale or sharing of data.
- No upload of your payment messages anywhere.

## Your control

Export everything, wipe everything, delete the app, and nothing remains elsewhere. Backups are encrypted with a passphrase only you know. If you lose the passphrase, Aevonex cannot recover your data.

## Contact

Open an issue at https://github.com/CodeByLiad/pursio.

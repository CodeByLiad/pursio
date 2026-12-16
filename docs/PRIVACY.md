# Pursio: Privacy statement (draft)

Draft 0.1, 2026-12-16. This will become the privacy policy in the app and on the project page. It describes what the app is designed to do.

## The short version

Pursio keeps your financial data **on your phone**. Jinatra has no server, no accounts and no analytics for Pursio, so Jinatra cannot see your data.

## What Pursio stores

- Your accounts, transactions, budgets, goals, bills, groups and debts, in an encrypted database on your device.
- If you turn on auto-capture: short-lived copies of bank messages for review and undo (7 days by default, adjustable), and rules the app learned from your corrections.

## What Pursio reads, and only if you allow it

| Permission | Why | Control |
|---|---|---|
| Notification access | Reads transaction notifications from the apps you tick | Off by default. Per-app allow-list. |
| SMS | Reads bank messages from senders you approve | Off by default. Per-sender allow-list. OTPs are discarded. |
| Email (IMAP) | Reads transaction emails from folders and senders you choose | Off by default. Credentials stay in the device keystore. |
| Notifications | Bill and budget reminders | Optional |

## What leaves your device, and only if you turn it on

| Feature | What is sent | To whom |
|---|---|---|
| Own-key AI | Aggregated figures for planning, or a single message for parsing | The AI provider you chose |
| Local AI model download | A request for the model file | The model host |
| Sync | Encrypted data segments | Your own WebDAV, Nextcloud or Syncthing target |
| IMAP | Mail requests | Your mail server |

With everything off, the app makes **no network requests**. The in-app **Privacy ledger** lists every request the app has made.

## What Pursio never does

- No advertising, tracking or analytics SDKs.
- No sale or sharing of data.
- No upload of your messages anywhere except to an AI provider you enabled, one message at a time, for parsing.

## Your control

Export everything, wipe everything, delete the app, and nothing remains elsewhere. Backups are encrypted with a passphrase only you know. If you lose the passphrase, Jinatra cannot recover your data.

## Contact

To be added before release.

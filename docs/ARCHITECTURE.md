# Pursio: Architecture

Status: draft 0.1, 2026-12-16. Describes intent. Nothing here is built yet.

## 1. Stack

| Layer | Choice | Why |
|---|---|---|
| Language | Kotlin | Native Android, first-class tooling |
| UI | Jetpack Compose with Material 3 | Modern, accessible, themeable |
| DI | Hilt, or manual DI if Hilt weighs on build reproducibility | Standard on Android, F-Droid friendly |
| Database | Room on SQLCipher (`net.zetetic:sqlcipher-android`) | Encrypted relational store with migrations |
| Async | Kotlin coroutines and Flow | Reactive UI over the database |
| Background | WorkManager | Reminders, sync, retention cleanup |
| Serialisation | kotlinx.serialization | Plain, auditable |
| Charts | Compose Canvas (own thin layer) | Avoids heavy or non-FOSS chart libraries, and allows table fallbacks |
| Local AI | llama.cpp through JNI | Mature on-device inference |
| Cloud AI | OpenAI-compatible HTTP client (user's base URL and key) | Works with many providers and self-hosted servers |
| Sync | WebDAV client, SAF folders (Syncthing) | No server of our own |
| Build | Gradle with version catalog, pinned dependencies | Reproducible builds |

**Hard rules:** no Google Play Services, Firebase, analytics or ad SDKs. Every dependency must be FOSS-licensed and GPLv3-compatible. Check each addition against the F-Droid inclusion policy.

## 2. Modules

```
app/                 Application, navigation, DI wiring
core/
  model/             Pure Kotlin domain types (Money, Account, Transaction ...)
  database/          Room, DAOs, migrations, SQLCipher setup
  security/          Keystore, app lock, backup encryption
  ui/                Design system, components, theme, charts
  common/            Dates, locale, formatting
engine/
  budget/            Rules engine (pure Kotlin, no Android deps)
  ai/                Provider interface, schema, validator
  parsing/           Message parsing pipeline (pure Kotlin)
feature/
  onboarding/ home/ transactions/ budgets/ goals/ bills/
  splits/ debts/ reports/ capture/ assistant/ settings/
sync/                Operation log, merge, WebDAV and folder transports
parserpacks/         Region packs (data files) and fixtures
```

`engine/*` and `core/model` are plain Kotlin so they can be unit tested on the JVM without an emulator. This is where correctness matters most.

## 3. Data model (core entities)

Money is `amountMinor: Long` plus `currency: String` (ISO 4217). No floating point anywhere in money maths.

| Entity | Key fields |
|---|---|
| Account | id, name, type, currency, openingBalanceMinor, archived |
| Category | id, name, icon, color, parentId, kind (expense, income) |
| Transaction | id, accountId, kind (expense, income, transfer), amountMinor, currency, categoryId, merchant, note, tags, occurredAt, source, confidence, rawRef, groupId |
| Transfer link | id, fromTxnId, toTxnId |
| Budget | id, period, categoryId, limitMinor, mode (manual, rules, ai) |
| LimitSnapshot | id, date, scope, limitMinor, reason, producedBy |
| Goal | id, name, targetMinor, deadline, priority, savedMinor, linkedAccountId |
| GoalAllocation | id, goalId, period, amountMinor, producedBy |
| Recurring | id, kind, templateTxn, rule (RRULE-like), nextDue, active |
| Group | id, name, currency, members |
| SplitEntry | id, groupId, txnRef, payerId, shares, kind (expense, settlement) |
| Debt | id, person, direction, principalMinor, dueDate, status |
| ParserRule | id, senderMatch, pattern, fieldMap, origin (pack, learned) |
| ReviewItem | id, rawText (short-lived), senderId, receivedAt, candidate |
| OpLog | id, entityType, entityId, field, value, hlc, deviceId, deleted |

Every row has `id` (UUID), `createdAt`, `updatedAt` (hybrid logical clock), and `deleted`.

## 4. Rules engine (`engine/budget`)

Pure function: `plan(state, period) -> Plan`, where `Plan` holds category budgets, daily and monthly limits, goal allocations and safe-to-spend, each with an `explanation`.

- Deterministic and total: any input produces a valid plan or a typed error.
- Property tests: limits never exceed available funds, goal minimums are met when feasible, the sum of allocations equals the amount allocated, and adjustments stay within the daily cap.
- The validator (below) reuses the same invariants.

### AI plan validator (`engine/ai`)

```
AiProvider.propose(request) -> RawJson
Schema.decode(RawJson)      -> ProposedPlan | SchemaError
Validator.check(plan, state)-> Ok | Violations
```

Any `SchemaError` or `Violations` rejects the proposal, and the rules-engine plan is shown with a note. A valid proposal is shown to the user as a draft, and nothing is applied before acceptance.

Providers implement one interface: `OpenAiCompatibleProvider` (cloud, user key) and `LocalLlamaProvider` (on device). The prompt, schema and few-shot examples live in versioned files in the repo, so they can be reviewed.

## 5. Parsing pipeline (`engine/parsing`)

```
Incoming (SMS | notification | email)
  -> Source filter (allow-listed sender or app only)
  -> Noise filter (OTP, promo, balance-only) -> drop, store nothing
  -> Local learned rules
  -> Country parser pack
  -> Generic parser (amount, currency, direction, merchant, account hint, date)
  -> if confident: create Transaction (source tag)
  -> else if AI enabled: AiParser -> Transaction tagged AI-parsed, or ReviewItem if low confidence
  -> else: ReviewItem
```

- A **parser pack** is a data file (JSON or TOML) of sender patterns and regexes with fixtures. Packs carry no executable code, so a community contribution cannot run code on a user's phone.
- **Learned rules** are created from a corrected ReviewItem, stored locally, and never uploaded.
- **Dedup** across channels uses amount, direction, an account hint and a short window.
- The raw text buffer is purged by a WorkManager job (default 7 days).
- Capture components: a `NotificationListenerService` (allow-listed packages) and an SMS receiver (`RECEIVE_SMS`, allow-listed senders). IMAP runs on a periodic worker and reads only chosen folders and senders.

## 6. Security

- **At rest:** the SQLCipher key is generated on first run and wrapped by an Android Keystore key. With an app PIN set, the wrapping also depends on a key derived from the PIN (Argon2id or scrypt), so the data stays unreadable without it.
- **App lock:** PIN and biometric via `BiometricPrompt`, an auto-lock timer, and `FLAG_SECURE` on sensitive screens.
- **Secrets:** IMAP password and API keys are stored in encrypted storage (Keystore-backed), never in plain preferences or logs.
- **Backups and sync payloads:** an authenticated encryption format (XChaCha20-Poly1305 or AES-GCM) with a key derived from the user passphrase (Argon2id). The format is versioned and documented.
- **Network:** a single `NetworkPolicy` gate. Each outbound feature (AI, IMAP, sync, model download, rates) must be explicitly enabled, and every call is recorded in the Privacy ledger. An integration test asserts that no requests are made with everything off.
- **Android flags:** `allowBackup="false"` for the app's database (users use Pursio's own encrypted backup instead), and no exported components other than those needed.
- **Logging:** none of the transaction content, message text or secrets goes to logs.

## 7. Sync and merge (`sync/`)

- State changes are recorded in an **append-only operation log**. Each operation carries a hybrid logical clock and a device ID.
- Devices exchange log segments through a transport: WebDAV, a shared folder (for Syncthing), or a QR payload for small group merges.
- Merge rules, applied in order:
  1. Operations are ordered by (HLC, deviceId) so every device converges on the same order.
  2. Per-field last-writer-wins, using the HLC.
  3. A delete beats a concurrent edit.
  4. Split-group entries added by different members never overwrite each other. They are unioned, and a conflicting edit of the same entry is flagged for review.
- The sync target stores only encrypted segments. Compaction rewrites old segments into a snapshot.
- Property tests generate random concurrent histories on several simulated devices and assert convergence.

## 8. Local model delivery

- Downloaded on request into app-private storage, with a published SHA-256 per model, checked before use.
- A device check reads RAM and ABI and warns before download.
- Inference runs in a separate process or a bounded thread pool with a memory guard, so an out-of-memory failure cannot corrupt the database. On failure the app falls back to the rules engine.

## 9. Testing strategy

| Level | What |
|---|---|
| Unit (JVM) | Money maths, rules engine, validator, parsers, merge logic |
| Property | Rules-engine invariants, merge convergence |
| Fixtures | A public, anonymised corpus of alert messages per country with expected parse results |
| Instrumented | Room and SQLCipher, migrations (every version to latest), the notification listener |
| UI | Compose tests for the critical flows (onboarding, quick-add, budget proposal) |
| Accessibility | TalkBack checks, contrast checks, font scale at 200% |
| Reproducibility | CI builds twice and compares output hashes |

## 10. Release and distribution

- Signing keys are never in the repo. Release builds are reproducible so F-Droid can sign with its own key or verify the developer's key.
- Metadata follows the F-Droid fastlane layout (`fastlane/metadata/android/...`).
- Anti-features are reviewed up front. The expected ones are *NonFreeNet* only if the user enables a non-free cloud AI provider, and none otherwise. This needs confirming with F-Droid policy before submission.
- Versioning is semver, with a changelog and a tagged release for each build.

## 11. Decisions pending

| Question | Leading option |
|---|---|
| Hilt or manual DI | Hilt unless it complicates reproducible builds |
| Chart approach | Own Canvas layer |
| Local model default | A small 1 to 3B quantised instruct model, chosen after device benchmarking |
| Parser pack format | JSON with a schema, validated in CI |
| Passphrase KDF | Argon2id, with parameters tuned for low-end phones |

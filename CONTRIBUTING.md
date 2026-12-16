# Contributing to Pursio

Pursio is in the planning stage. Code contributions will open once the first milestone lands. Until then, the most useful help is feedback on the documents in [`docs/`](docs/).

## Ground rules

- **License:** by contributing you agree your work is licensed under GPLv3.
- **No proprietary or tracking dependencies.** No Google Play Services, Firebase, analytics or ad SDKs. Every dependency must be FOSS and GPLv3-compatible.
- **Privacy first.** Do not add network calls without a feature the user explicitly enables and a Privacy ledger entry.
- **Money is integers.** Use minor units plus a currency code, never floating point.
- **Rules before AI.** The AI layer proposes and the rules engine validates. Do not make a core feature depend on AI.

## Parser packs (planned)

Regional parser packs let Pursio read bank alerts from any country. A pack is a data file with sender patterns, regexes and **fixtures** (example messages with the expected result). Packs contain no code. Fixtures must be anonymised: replace names, account numbers and amounts that identify a person.

## Reporting issues

Open a GitHub issue. Never include real financial data, account numbers or full message texts.

## Security

Report vulnerabilities privately to the maintainers (contact to be added) rather than in a public issue.

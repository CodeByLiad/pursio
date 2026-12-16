# UI research (Mobbin)

Date: 2026-12-16. Source: [Mobbin](https://mobbin.com) iOS finance apps. Mobbin has no Android library, so these are pattern references only. Pursio will use Material 3 conventions on Android, not copies of iOS layouts. Screens are cited by link, and none are reproduced in the repo.

## What I searched

Home dashboard, budgets by category, add-transaction, savings goals, onboarding, recurring bills, split expenses, and AI assistant. Apps seen include Rocket Money, Monarch, Copilot, YNAB, Quicken, Buddy, N26, Monzo, Origin, GoPay, Dave, Kit, Splitwise, Cleo, Cash App, bunq and Up.

## Findings by area

### Home and dashboard
- Winners lead with **one number the user cares about**. Monzo shows "left to spend" for the period with days remaining ([Monzo summary](https://mobbin.com/screens/b46e0b3e-06a2-45df-9b84-efe04471c0ee)). Copilot shows spent versus last month with a pace line ([Copilot](https://mobbin.com/screens/39e851c1-7c5d-4f1e-bf81-1c3be05e5566)).
- A **target line** (ideal spending pace) on the chart tells the user at a glance whether they are ahead or behind. See the [Monzo trends](https://mobbin.com/screens/b133d628-fd50-4d2f-8f6c-75739d474379) screen.
- Dashboards in Quicken and Rocket Money are account-first and dense. That suits net-worth tracking, not a student who wants to know "can I spend today?"
- Rocket Money's **setup checklist card** ("Complete setup 5/7") is a good way to introduce features after a skippable onboarding ([Rocket Money dashboard](https://mobbin.com/screens/e1dec838-63b0-442f-90f3-89f6668cc84e)).

**Pursio takeaway:** the home screen's hero is a **Safe-to-spend today** number, backed by a month pace chart. Accounts come second, and setup tasks sit in a dismissible checklist.

### Budgets
- Per-category rows with a thin progress bar and `spent / budget` are the common pattern ([Copilot](https://mobbin.com/screens/d9ca88ae-5d46-4213-a5aa-5afeb48d4d06), [Buddy](https://mobbin.com/screens/8df06370-a276-4f11-8533-d92ec4b012d1)).
- Colour carries status: green on track, amber close, red over. Colour alone fails accessibility, so Pursio adds an icon and text label.
- YNAB groups categories and shows "needed this month" ([YNAB](https://mobbin.com/screens/df907708-c21e-4fb4-970a-c747b1bb7a01)). It is powerful but heavy for beginners.
- Origin's arc gauge with an inline "Edit budget" is compact ([Origin](https://mobbin.com/screens/b7009c55-57d6-4589-bb0d-8d7211d79e9d)).

**Pursio takeaway:** simple category bars by default. Show a **daily limit** per category and overall, with a visible "AI-adjusted" or "auto-adjusted" badge that the user can tap to see why a limit changed.

### Adding a transaction
- The fastest forms put a **big amount and a number pad first**, then category, then optional details. See [Buddy](https://mobbin.com/screens/856f4860-66cf-415b-a737-fe0519b4ea3b) and [GoPay](https://mobbin.com/screens/e6486a1f-5931-4271-886a-013198d1788c). GoPay shows recent categories as one-tap chips, including a `000` key for large-currency regions.
- Expense, income and transfer sit in a segmented control at the top of the sheet ([Buddy](https://mobbin.com/screens/856f4860-66cf-415b-a737-fe0519b4ea3b), [Monarch](https://mobbin.com/screens/9e0c8239-7b19-47b6-97d2-c4a2453e1122)).
- Quicken's field-first form is slower ([Quicken](https://mobbin.com/screens/a133ef27-b5c7-4152-b022-2fa2f5f25e63)).

**Pursio takeaway:** a bottom sheet with the number pad, a segmented Expense/Income/Transfer control, category chips and a note field, with date defaulting to today. Target: a typical expense logged in under 5 seconds.

### Savings goals
- Progress rings and bars are the norm. Rocket Money adds milestone badges and streaks ([Rocket Money goals](https://mobbin.com/screens/bc3080e7-8f92-4d61-8e35-77a47cf4c661)). Kit uses big coloured cards with days left ([Kit](https://mobbin.com/screens/0db5fd9f-2108-44e5-b323-e181b96326b3)), which fits a student audience.
- Quicken shows on-track status plus "available / spent / left to save" ([Quicken](https://mobbin.com/screens/ae165087-821c-4ef6-b5df-c407f1167d57)).
- Copilot's empty goals tab is a lesson: an empty state needs a clear call to action ([Copilot goals](https://mobbin.com/screens/05906c98-edab-4f98-91a9-bbed376ff424)).

**Pursio takeaway:** goal cards with a ring, saved/target, deadline and an on-track label. Multiple goals are first class, with a monthly allocation per goal that the AI and rules engine can propose.

### Onboarding
- Rocket Money's setup flow asks about income first, with a **recommended** option and a "which should I choose?" link ([flow](https://mobbin.com/flows/d4cc0f80-7fe5-4bcb-b0d7-64617e591927)). It then confirms detected recurring bills so the user can uncheck some.
- The flow has a persistent progress bar and a close (X) control.

**Pursio takeaway:** Skip must be always visible. Short flow: country and currency, income range, optional first account, optional notification/SMS access, optional AI setup. Every step can be skipped and revisited later in a setup checklist.

### Recurring bills
- Grouping by cadence (biweekly, monthly, annual) with a due-in-N-days label works well ([Origin](https://mobbin.com/screens/3441dd7a-d41e-4406-950a-299684f6dc02)). Inactive items are greyed out.
- Monzo links list to a calendar view ([Monzo scheduled](https://mobbin.com/screens/b46e0b3e-06a2-45df-9b84-efe04471c0ee)).
- Cleo's "bills due" total for the period is useful ([Cleo](https://mobbin.com/screens/440f077a-0907-4e74-b57f-ffa5a0ccf8f8)).

**Pursio takeaway:** a Bills tab grouped by cadence, a "due this month" total, a calendar toggle, and reminders. Bills feed the "committed spending" that reduces safe-to-spend.

### Split expenses
- Splitwise's group balances with "Remind" and "Settle up" ([Splitwise](https://mobbin.com/screens/a65c5e3d-efa0-456e-8cf2-dc87f760e198)), and a "simplify debts" option, are the reference.
- Monzo shares a group by **QR code and link**, which matches Pursio's peer-to-peer option ([Monzo split](https://mobbin.com/screens/b6b0c41b-83ee-44bf-8850-16fb42188b20)).
- GoPay splits itemised bills with per-item member selection ([GoPay](https://mobbin.com/screens/6cb95824-5b9d-47a7-acd7-339e76459f4a)).

**Pursio takeaway:** groups, equal and custom splits, a balances view with simplify-debts, and a shareable summary image/text. The QR merge flow is for the peer-to-peer option.

### AI assistant
- Cash App uses **suggested prompts** and a visible "AI can make mistakes, double-check responses" note ([Cash App](https://mobbin.com/screens/56ff5f1d-e0ad-4657-90e3-ab6ba37081e2)).
- bunq's balance prediction explains risk ("you may not make the end of the month") and links to tips ([bunq](https://mobbin.com/screens/f5ca0ce0-971b-4d41-a5e3-d957be27fbec)). That is the pattern Pursio's auto-adjusted limits need.
- Up asks permission before automating savings ([Up](https://mobbin.com/screens/46dbc745-e105-46f8-a823-e4f60a64fc03)).
- Cleo's chatty persona is distinctive but off-brand for a privacy-first FOSS app ([Cleo](https://mobbin.com/screens/0c454f50-2831-4dc0-bf95-9a75b58dcbca)).

**Pursio takeaway:** a calm assistant with suggested prompts, a clear "AI-proposed, you approve" step for budgets, an explanation line for every automatic limit change, and an offline-capable rules engine behind it.

## Design implications for Pursio

1. **Lead with safe-to-spend.** It is the answer to the question students actually ask.
2. **Speed of entry decides retention.** The number pad sheet should be one tap from anywhere.
3. **Explain every automatic change.** Auto-adjusting limits will feel arbitrary without a reason line.
4. **Never rely on colour alone** for budget status.
5. **Mark AI output** and always allow edit or undo.
6. **Empty states carry the product** for a new user with no data, so design them deliberately.
7. **Dense account-first dashboards are for power users.** Keep them one level down.

## Gaps and caveats

- No Android references were available. Material 3 patterns (bottom navigation, FAB, bottom sheets, predictive back) will be applied during design.
- Several top apps (Monarch, Copilot, Rocket Money) are bank-sync based. Pursio is not, so its "needs review" inbox and auto-logged-from-SMS states have no direct reference and need original design.
- The research covers layout patterns, not brand. Visual identity (colour, type, icon) is a separate design step.

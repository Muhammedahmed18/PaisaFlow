# PaisaFlow — Project Specification

**Product:** PaisaFlow  
**Tagline:** Take control of your money.  
**Platform:** Android  
**Initial currency:** Pakistani Rupee (PKR)  
**Storage model:** Local-first / offline-first  
**Primary stack:** Kotlin, Jetpack Compose, Material 3 Expressive

## 1. Product vision

PaisaFlow is a private, straightforward personal finance manager for tracking everyday income and expenses. It should help a user quickly understand:

- How much money they currently have.
- How much they earned and spent during a selected period.
- Where their money is going.
- How their money is split across their accounts.

The first release should prioritize accuracy, reliability, ease of use, and a polished native Android experience over feature quantity.

## 2. Product principles

1. **Financial correctness first.** Every balance, total, and chart must be derived from consistent transaction rules.
2. **Offline by default.** Core functionality must work without an account, server, or internet connection.
3. **Privacy by design.** Financial records remain on-device unless the user explicitly exports or backs them up.
4. **Fast everyday workflows.** Adding or reviewing a transaction should require minimal effort.
5. **Clear, honest presentation.** Avoid misleading totals, ambiguous dates, or decorative charts that obscure meaning.
6. **Incremental development.** Build and verify one coherent feature at a time.

## 3. Target user and initial assumptions

- A single person managing their own everyday finances.
- One local profile and one primary currency in the initial release.
- PKR is the initial currency, with appropriate formatting and localization.
- No mandatory sign-in, cloud account, or network permission.
- The user may have an existing amount of money when first installing the app; onboarding should provide a clear way to establish an opening balance.

These are initial product assumptions, not reasons to prevent future extensibility.

## 4. MVP scope — version 1.0

### 4.1 Dashboard

- Show current balance ("Available"), the total of the accounts not kept in Savings, and the Savings total apart from it. Tapping either lists its accounts and their balances.
- A balance below zero is shown without a minus sign, in the warning colour.
- Show income and expenses for the current month.
- Show recent transactions.
- Provide a prominent action to add a transaction.
- Show a useful empty state when no transactions exist.
- Clearly distinguish current balance from current-month net activity.

### 4.2 Transactions

Support income and expense transactions.

Each transaction should support:
- Amount.
- Type: income or expense.
- Category.
- Account.
- Date and optional time.
- Optional note or description.
- Creation and last-updated timestamps.

Users must be able to:
- Add a transaction.
- View transaction details.
- Edit a transaction.
- Delete a transaction with an appropriate confirmation.
- Press and hold a transaction in a list to edit it; the edit form also offers Delete (changed 2026-12-24).
- A category can have subcategories, one level deep; picking one is optional (added 2026-12-24).
- Browse transaction history.
- Search and filter by type, category, and date range.

### 4.3 Categories

- Provide sensible default income and expense categories.
- Allow users to create and edit custom categories.
- Keep income and expense categories distinguishable.
- Prevent deleting a category in a way that breaks existing transaction history.
- Prefer archiving or disabling categories that are already in use.

### 4.4 Accounts

- Support several accounts (for example cash, bank, mobile wallet), all in PKR.
- Each account has a name and its own opening balance and current balance.
- Every transaction belongs to one account.
- An account can be left out (for example savings): it then counts neither in the current balance nor in income and expenses, though it keeps its own balance and history.
- Do not delete an account in a way that breaks existing transaction history; archive it instead.

### 4.5 Insights

- Provide basic income-versus-expense summaries.
- Show expense distribution by category.
- Support clear date ranges, starting with the current month.
- Ensure charts and summary totals use the same underlying calculations.

### 4.6 Settings

- Light, dark, and system theme preference.
- Currency choice (PKR by default, plus USD, EUR, GBP, AED, SAR), one for the whole app, with no conversion.
- Optional wallpaper colours (Android 12+) and a pure black dark theme.
- Account management, including each account's opening balance, with a clear explanation of its effect.
- Basic app information and data-management entry points.

### 4.7 CSV export and import (added 2026-12-24)

- The user can export opening balances, income, expenses and transfers to a CSV file, and import a file in the same format.
- The app also imports a TrackWallet export (added 2026-12-24): a subcategory stays under its category, the two rows of a transfer become one transfer, and the preview is shown first as for any import.
- The app imports other apps' CSV files (added 2026-12-24): it guesses the separator, encoding, header line, date and number formats, and the user confirms what each column holds. Rows that cannot be read are listed, and the user may choose to skip them; the save is all or nothing. Excel and PDF files are not read, and nothing is converted between currencies.
- Import shows a preview first, skips entries already present, and applies everything or nothing.
- Files are chosen with the Android file picker. No permission or internet access is needed.
- CSV is for moving entries and using spreadsheets. It is not a full backup; JSON backup and restore stays later scope.

## 5. Later scope — not required for MVP

Potential later releases may consider:
- Monthly budgets: one overall limit first (spent, limit, remaining; income never counts as spending), then category budgets.
- More advanced analytics and period comparisons.
- JSON backup and restore.
- Receipt attachments.
- Recurring transactions.
- Transfers between accounts.
- Debt tracking.
- Optional encrypted backup or synchronization.

Do not implement these early simply because they may be useful eventually. Revisit them after the MVP is stable and user needs are clearer.

## 6. Explicit MVP exclusions

Unless the product owner approves a scope change, do not include:
- Mandatory cloud accounts or sign-in.
- Bank account connections or automatic bank scraping.
- Cryptocurrency or investment tracking.
- Shared household or multi-user finance.
- Automatic SMS transaction parsing.
- Ads, subscriptions, or monetization infrastructure.
- Complex accounting or business bookkeeping.
- Multi-currency conversion.

## 7. Financial rules and data integrity

### 7.1 Money representation

- Never use `Float` or `Double` for stored monetary values or financial calculations.
- Store amounts as integer minor units (`Long`), representing paisa for PKR.
- Define and consistently apply the conversion between displayed rupees and stored paisa.
- Use decimal-safe parsing and formatting at UI boundaries.
- Validate overflow and reject invalid or non-positive transaction amounts where appropriate.

### 7.2 Transaction semantics

- Store transaction amounts as positive values.
- Transaction type determines the financial effect:
  - Income increases balance.
  - Expense decreases balance.
- Do not encode expense as a negative amount and then subtract it again.
- Editing or deleting a transaction must correctly update all derived totals.

### 7.3 Balance calculation

For each account:

`Account balance = Opening balance + Account income - Account expenses`

The current balance is the sum of the balances of accounts that are not left out.

The dashboard's monthly income and expense figures must be calculated only for the selected month. They must not be confused with lifetime totals or current balance.

### 7.4 Dates and periods

- Use a consistent local-date interpretation for user-entered transaction dates.
- Use start-inclusive and end-exclusive date ranges for queries where practical.
- Handle month boundaries, year boundaries, leap years, and timezone changes deliberately.
- Make the date range visible wherever a total or chart is shown.

### 7.5 Categories and historical records

- Existing transactions must remain understandable if a category is renamed or archived.
- Avoid destructive category deletion when transactions reference that category.
- Define database foreign-key behavior intentionally.

### 7.6 Opening balance

Each account has an opening balance representing money already available in it before tracking started. Onboarding should let the user enter it for the first account. The app must explain that this is a starting figure, not income, and must avoid counting it again as a transaction.

Any later change to the opening balance must be explicit and must update the displayed current balance consistently.

## 8. Navigation and key screens

Suggested bottom navigation:
- Home
- History
- Insights
- Settings

Transaction creation should be accessible through a prominent FAB or equivalent primary action. Category management and account management may initially live under appropriate settings or insights destinations, provided navigation remains easy to understand.

Expected screen states include:
- Initial onboarding.
- Empty dashboard.
- Dashboard with data.
- Empty transaction history.
- Filtered history.
- Add/edit transaction.
- Category management.
- Account list and add/edit account.
- Insights with and without data.
- Loading, error, and confirmation states where relevant.

Navigation details should be finalized during the UI/UX planning phase before implementation.

## 9. Technical direction

Preferred initial approach:
- Kotlin.
- Jetpack Compose.
- Material 3 Expressive using stable, compatible APIs.
- Room for persistent structured data.
- DataStore for lightweight preferences.
- Kotlin Coroutines and Flow.
- MVVM with Repository pattern.
- Navigation 3.
- Manual dependency injection.
- Charts drawn in Compose, with accessible labels and no chart library.

Start with a single app module unless inspection or a concrete requirement justifies modularization. Avoid adding dependencies without a clear benefit.

## 10. Quality requirements

- Core flows must work entirely offline.
- Financial calculations must be deterministic and unit-tested.
- Database migrations must preserve user data.
- UI must support light and dark themes.
- Support appropriate text scaling and accessibility semantics.
- Avoid unnecessary permissions.
- Avoid logging transaction details or other sensitive financial data.
- Handle empty, invalid, and error states thoughtfully.
- Maintain responsive performance with realistic transaction counts.

## 11. Definition of MVP completion

The MVP is not complete until:
- Users can establish an opening balance for each account.
- Users can create, edit, and delete income and expense transactions.
- Categories work without corrupting historical records.
- Current balance and period totals are correct.
- Account balances are correct and add up to the current balance.
- History search and filters work.
- Insights agree with transaction data.
- Data persists across app restarts.
- Core functionality works without internet access.
- Important financial logic has automated tests.
- No known data-loss or balance-calculation defects remain.

## 12. Product decisions requiring confirmation

Before implementing the relevant feature, raise unresolved decisions rather than silently inventing behavior. Examples:
- Whether transaction time is required or date-only is sufficient.
- Whether the opening balance can be edited after onboarding and how changes are audited.
- Whether money can be moved between accounts with a transfer.
- Whether users can create separate income and expense category sets.
- Whether export/backup is part of the first public release.

Record approved decisions in `TECHNICAL_DECISIONS.md` or an appropriate product section.

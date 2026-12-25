# PaisaFlow — Technical Decisions

This document records approved technical choices. Proposed choices are not automatically approved. Update this file when a decision is confirmed or deliberately changed.

## 1. Current baseline

| Area | Initial direction | Status |
|---|---|---|
| Platform | Android only | Approved |
| Language | Kotlin | Approved |
| UI | Jetpack Compose | Approved |
| Design | Material 3 Expressive with Compose Material 3 1.5.0, stable APIs preferred | Approved |
| Currency | One for the whole app: PKR (default), USD, EUR, GBP, AED or SAR, no conversion | Approved 2026-12-24 |
| Storage | Local-first / offline-first | Approved |
| Structured persistence | Room | Approved |
| Preferences | DataStore | Approved |
| Architecture | MVVM + Repository | Approved |
| Async work | Coroutines + Flow | Approved |
| Navigation | Navigation 3 | Approved |
| Dependency injection | Manual, one small app container, no library | Approved |
| Charts | Drawn in Compose, no chart library | Approved |

## 2. Architecture direction

Prefer a simple, maintainable separation of concerns:

- **UI:** Compose screens, reusable components, UI state, and user events.
- **Domain:** business rules, use cases where they add clarity, and financial calculations.
- **Data:** Room entities/DAOs, repositories, data mapping, and preferences.

Use MVVM with repositories. Avoid creating layers or abstractions that do not solve a real project need. Begin with one app module unless a concrete requirement justifies additional modules.

## 3. Data and persistence

### Room

Use Room for structured financial records, including:
- Transactions.
- Categories.
- Accounts.
- Monthly budget configuration (table exists; the feature is after the MVP).
- Any additional entities approved during design.

Define primary keys, indexes, relations, and foreign-key behavior intentionally. Consider query patterns for date ranges, category filters, and transaction history.

### DataStore

Use DataStore for lightweight preferences such as:
- Theme preference.
- Onboarding completion.
- Non-financial UI preferences.

Do not store the transaction ledger in preferences.

## 4. Monetary representation

- Store money as integer minor units using `Long`.
- For PKR, the stored unit is paisa.
- Do not use `Float` or `Double` for monetary storage or arithmetic.
- Parse user input using decimal-safe logic.
- Format amounts for display at the UI boundary.
- Define rounding and precision behavior explicitly.
- Amount fields add the commas while the user types (1,234,567.50), so the user never types one. Every amount field must use `acceptAmountInput` and `amountCommaPositions` in `domain/money/AmountInput.kt`.
- Test large values, invalid input, and boundary conditions.

A transaction stores a positive amount. Its type determines whether it increases or decreases the balance.

## 5. Financial calculation ownership

Keep financial calculations outside composables and in testable domain code.

Required baseline:
- Account balance = opening balance + account income - account expenses. Current balance = sum of the balances of accounts not left out.
- Period income = income transactions within the selected period.
- Period expenses = expense transactions within the selected period.
- Budget spending (after the MVP) includes qualifying expenses only.

Avoid duplicating calculation logic in dashboards, charts, and history screens. Reuse a single well-defined source of truth.

## 6. Dates and time

- Use appropriate date/time types rather than loosely formatted strings for internal logic.
- Define whether transaction dates are date-only or include time before implementing the transaction model.
- Use start-inclusive/end-exclusive query boundaries where practical.
- Test month/year boundaries, leap years, and timezone changes.
- Keep displayed date formatting localized and unambiguous.

## 7. Reactive data flow

Use repository APIs that expose observable data with Flow where appropriate. ViewModels should expose UI state using StateFlow or another established project convention. Compose screens should collect state in a lifecycle-aware way.

Keep UI events, state updates, and one-off effects clearly separated. Avoid putting database access or financial business rules directly in composables.

## 8. Dependency policy

- Inspect existing Gradle configuration before proposing versions.
- Check compatibility among Android Gradle Plugin, Gradle, Kotlin, Compose compiler/plugin, Compose libraries, and AndroidX dependencies.
- Prefer stable releases.
- Do not upgrade the toolchain as part of an unrelated feature.
- Add a dependency only when its benefit is clear and maintenance status is acceptable.
- Record the reason for any significant dependency choice.

## 9. Data integrity and migrations

- Preserve user data across schema changes.
- Provide and test Room migrations.
- Do not use destructive migration fallbacks for user financial data unless the product owner explicitly approves the data-loss risk.
- Handle category archival and transaction references safely.
- Ensure transaction edits and deletions update all derived views consistently.

## 10. Privacy and permissions

- Core features must work without network access.
- Do not add analytics, advertising, crash-reporting SDKs, cloud sync, or bank integrations without explicit approval.
- Request only permissions necessary for an approved feature.
- Avoid writing sensitive financial details to logs.
- Explain any feature that would transmit user data off-device.

## 11. Testing direction

- Unit tests for money parsing, formatting, balance calculations, and date ranges.
- Room tests for inserts, updates, deletes, queries, relations, and migrations.
- ViewModel tests for state and event behavior.
- Compose UI tests for critical flows such as adding a transaction.
- Regression tests for defects discovered during development.

## 12. Phase 0 decisions

Approved on 2026-12-24. Details are in the Phase 0 plan: https://claude.ai/artifact/FhKsWFeyhb8fnkdinUvsni
Screen mock-ups: https://claude.ai/artifact/2KvtwvQ32YLbTzQc1JNdu6

- Minimum Android 8.0 (API 26); compile against API 37.1 (required by the Compose 1.13 test libraries), target API 37.
- Room 3 (`androidx.room3`).
- Transaction date required, time optional. No future-dated transactions in 1.0.
- Monthly budget (moved to after the MVP on 2026-12-24) follows calendar months; a limit carries forward until changed.
- Opening balance is per account, zero or more, editable with confirmation, without change history.
- Category name, icon and colour are user-chosen; categories in use are archived, not deleted.
- Amounts show as Rs 1,234,567.50, with paisa hidden when zero.
- Android cloud backup is off. Export and backup come after 1.0.
- App ID: com.paisaflow.app.

## 13. Decision log

Add entries in this format:

| Date | Decision | Reason | Impact |
|---|---|---|---|
| 2026-12-24 | Use Room for structured persistence | Product owner's choice | Requires schema and migration management |
| 2026-12-24 | Use MVVM with the Repository pattern | Product owner's choice | UI state comes from ViewModels backed by repositories |
| 2026-12-24 | Approve the Phase 0 plan (architecture, database, screens, section 12) | Product owner's review | Phase 1 can start |
| 2026-12-24 | Use Compose Material 3 1.5.0 | Product owner's choice; latest stable release | Toolchain must be compatible; experimental APIs still need approval |
| 2026-12-24 | Amount fields insert commas automatically, grouped in threes | Product owner's request | Applies to the transaction, budget and opening balance fields when they are built |
| 2026-12-24 | Add and edit transaction open in a Material 3 ModalBottomSheet | Product owner's request | Uses an API marked experimental in Material 3 1.5.0; closing with unsaved input asks first |
| 2026-12-24 | Monthly budgets move to after the MVP; multiple accounts become Phase 7 | Product owner's request | Home shows no budget card; the accounts design is reviewed before code |
| 2026-12-24 | An account can be left out of the current balance and of income and expense figures | Product owner's request, for savings accounts | Schema version 3; period figures, later Insights and budgets included, and the current balance skip those accounts; each account's own balance does not |
| 2026-12-24 | Subcategories, one level deep, and more category and account icons | Product owner's request | Schema version 4 adds `categories.parentId`, and version 5 indexes the transaction's category key; names stay unique within a type; icons are bundled Material Symbols (Apache 2.0) |

Do not fill this log with unapproved assumptions.

### 2026-12-24: Currencies, wallpaper colours and pure black (product owner)
- The user picks one currency in onboarding and can change it in Settings. It changes the symbol only.
- The teal palette stays the default. Wallpaper (dynamic) colours are an option on Android 12 and later.
- A "Pure black" switch gives the dark theme a black background.

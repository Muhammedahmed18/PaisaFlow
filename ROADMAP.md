# PaisaFlow — Development Roadmap

This roadmap is a planning guide, not permission to implement every item. Each phase requires inspection, a proposed plan, and explicit approval before code changes.

## Development workflow

For every phase:
1. Inspect relevant code and existing behavior.
2. Identify requirements and unresolved decisions.
3. Propose a small implementation plan and affected files.
4. Wait for approval.
5. Implement only the approved scope.
6. Run relevant tests and build checks.
7. Review results before moving to the next phase.

## Phase 0 — Project discovery and planning

- [x] Read all project context documents.
- [x] Inspect repository structure and Gradle configuration.
- [x] Confirm minimum Android version and toolchain compatibility.
- [x] Assess architecture and dependency choices.
- [x] Identify missing product decisions.
- [x] Present a phased implementation proposal.
- [x] Design the database and have it reviewed.
- [x] Design the screens (UI/UX) and have them reviewed.

**Exit criteria:** product owner approves the requirements, architecture, technical baseline, database design, UI/UX design, and first implementation phase. No code is written before this.

## Phase 1 — Project foundation

- [x] Establish or verify the Android project structure.
- [x] Configure approved dependencies and build conventions.
- [x] Establish theme setup and app entry point.
- [x] Establish navigation foundation.
- [x] Add baseline testing configuration.

**Exit criteria:** app builds and launches with the approved foundation; no unrelated features are added.

## Phase 2 — Data model and persistence

- [x] Finalize transaction, category, and budget data models.
- [x] Implement Room database and DAOs.
- [x] Implement repositories.
- [x] Implement safe initial database creation and migration strategy.
- [x] Add persistence and query tests.

**Exit criteria:** data operations are tested and survive app restarts.

## Phase 3 — Financial domain logic

- [x] Implement safe PKR amount parsing and formatting.
- [x] Implement balance calculation.
- [x] Implement period income and expense calculations.
- [x] Implement budget calculations.
- [x] Implement date-range helpers.
- [x] Add boundary and regression tests.

**Exit criteria:** core financial rules are covered by tests and produce consistent results.

## Phase 4 — Categories

- [x] Add default categories.
- [x] Add custom category creation and editing.
- [x] Implement safe category archival behavior.
- [x] Test category references.

**Exit criteria:** categories can be created, edited, and archived safely.

## Phase 5 — Transaction management

- [x] Add transaction creation.
- [x] Add category selection to transaction entry.
- [x] Add transaction details.
- [x] Add transaction editing.
- [x] Add transaction deletion and confirmation.
- [x] Add transaction history.
- [x] Add search and filters.
- [x] Add empty and validation states.
- [x] Test that category changes keep historical transactions correct.

**Exit criteria:** the complete transaction workflow works and persists correctly, and category changes never make existing history invalid or confusing.

## Phase 6 — Dashboard

- [x] Display current balance.
- [x] Display current-month income and expenses.
- [x] Display recent transactions.
- [x] Add a prominent transaction-entry action.
- [x] Add first-use and empty states.

**Exit criteria:** dashboard values reconcile with the transaction ledger.

## Phase 7 — Multiple accounts

- [x] Review and approve the accounts design (database, migration, screens).
- [x] Migrate the database, keeping existing transactions in a first account.
- [x] Add account creation, editing, and safe archival, each with its own opening balance.
- [x] Choose an account when adding or editing a transaction.
- [x] Show each account's balance and the total on Home.
- [x] Filter history by account.
- [x] Test the migration and balance totals.

**Exit criteria:** account balances add up to the total, and no existing data is lost in the migration.

## Phase 8 — Insights

- [x] Add income-versus-expense summary.
- [x] Add category expense breakdown.
- [x] Add date-range selection.
- [x] Add accessible labels and textual summaries.
- [x] Test chart totals against source transactions.

**Exit criteria:** insights are accurate, understandable, and consistent with history.

## Phase 9 — Settings and data management

- [x] Add theme preference.
- [x] Add first-launch onboarding with the first account's opening balance (other accounts get theirs on the account screen from Phase 7).
- [x] Add app information.
- [x] Evaluate export and backup requirements separately.
- [x] Add tests for preference persistence.

**Exit criteria:** settings persist and financial-impacting controls explain their effects.

## Phase 10 — CSV export and import

Added by the product owner on 2026-12-24, ahead of release readiness.

- [x] Approve the CSV format and import rules before implementation.
- [x] Export accounts' opening balances, income, expenses and transfers to a CSV file.
- [x] Import that format, with a preview, duplicate detection and clear messages for bad rows.
- [x] Apply an import completely or not at all.
- [x] Protect exported text against spreadsheet formula injection.
- [x] Choose files with the Android file picker, with no new permission.
- [x] Add export-then-import round-trip tests.

**Exit criteria:** exporting and importing into a fresh install gives the same entries and balances.

## Phase 11 — Release readiness

- [x] Run full test suite.
- [x] Verify offline operation.
- [x] Review accessibility and large text.
- [x] Review light and dark themes.
- [x] Test database migrations and data retention.
- [x] Test realistic transaction volumes.
- [x] Review privacy and permissions.
- [x] Fix release-blocking defects.
- [ ] Prepare release notes only after approved release scope is complete.

**Exit criteria:** MVP definition in `PROJECT_SPEC.md` is satisfied and release is explicitly approved.

## Later candidates — after MVP

- [ ] Monthly overall budget: setup and editing, spent/remaining/limit, progress on Home, month boundaries, over-budget state.
- [ ] Category-specific budgets.
- [ ] Advanced analytics and period comparisons.
- [ ] JSON backup and restore.
- [ ] Receipt attachments.
- [ ] Recurring transactions.
- [ ] Transfers.
- [ ] Debt tracking.
- [ ] Optional encrypted backup or synchronization.

Do not begin later candidates until the MVP is stable and the product owner prioritizes them.

## Progress notes

Update this section after approved milestones:

| Date | Phase / feature | Status | Notes |
|---|---|---|---|
| 2026-12-24 | Phase 0 — discovery and planning | Approved | Repository holds only a README; no app code yet |
| 2026-12-24 | Phase 1 — project foundation | Approved | Build, unit tests and lint pass; files in phase-1/, committed by the product owner |
| 2026-12-24 | Phase 2: data model and persistence | Approved | Room 3 database, repositories and settings storage; 27 tests pass on the JVM; code in phase-2/ |
| 2026-12-24 | Phase 3: financial domain logic | Approved | Money, balance, budget and date ranges, with automatic commas for amount fields; 57 tests pass; code in phase-3/ |
| 2026-12-24 | Phase 4: categories | Approved | Default and custom categories with archive and restore; 67 tests pass; code in phase-4/ |
| 2026-12-24 | Phase 5: transaction management | Approved | Add and edit in a bottom sheet, details, delete, history with search and filters; 80 tests pass; code in phase-5/ |
| 2026-12-24 | Improvements before Phase 6: categories | Approved | Add and edit in a bottom sheet, press-and-hold reordering, messages after add, delete and archive; 82 tests pass; code in phase-5-categories/ |
| 2026-12-24 | Phase 6: dashboard | Approved | Home with balance, month income and expenses, recent entries, Add button and empty state; press and hold to delete; predictive back turned on; 87 tests pass; code in phase-6/ |
| 2026-12-24 | Phase 7: multiple accounts | Approved | Accounts and transfers, and a switch to leave an account (such as savings) out of the balance and totals; database version 3; 99 tests pass; code in phase-7/ |
| 2026-12-24 | Phase 8: insights | Approved | Income against expenses and spending by category for this month, last month or chosen dates; 105 tests pass; code in phase-8/ |
| 2026-12-24 | Phase 9: settings and data management | Approved | Onboarding, theme, currencies, pure black, dynamic colour, app information; 114 tests pass; code in phase-9-themes/ |
| 2026-12-24 | Phase 10: CSV export and import | Approved | Export, and import with preview, duplicate detection and all-or-nothing saving; 129 tests pass; code in phase-10-csv/ |
| 2026-12-24 | Phase 11: release readiness | Built, release not yet approved | Version 1.0.0; 129 tests pass, lint clean; checks ran on a build server, not yet tried on a real phone; launcher icon and release signing key still needed; release notes are a draft; code in phase-11-release/ |

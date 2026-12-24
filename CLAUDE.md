# Claude Code Instructions — PaisaFlow

## 1. Authority and source of truth

Read these project documents before making project-level decisions:

1. `PROJECT_SPEC.md` — product requirements and scope.
2. `TECHNICAL_DECISIONS.md` — approved technical choices.
3. `UI_UX_GUIDELINES.md` — visual and interaction direction.
4. `ROADMAP.md` — current development phase and progress.

If documents conflict, do not guess. Explain the conflict and ask for clarification. The product owner’s explicit, latest instruction takes precedence.

## 2. Mandatory workflow

### First interaction with a project

- Inspect the repository structure and existing code.
- Read the project documents and relevant build configuration.
- Identify the current architecture, conventions, dependencies, and existing functionality.
- Report findings, risks, gaps, and a proposed implementation plan.
- Do not implement anything until the product owner explicitly approves the plan.

### For each feature or change

1. Restate the requested outcome and scope.
2. Inspect the relevant existing implementation first.
3. Identify reusable code and existing behavior.
4. Propose the smallest appropriate change, affected files, and tests.
5. Wait for explicit approval.
6. Implement only the approved scope.
7. Run relevant tests and build checks.
8. Report changed files, behavior, test results, and remaining concerns.
9. Wait for review before starting another feature.

Do not interpret silence, a request for analysis, or a request for a plan as implementation approval.

## 3. Strict repository and Git rules

- Never commit or push to GitHub.
- Never create, delete, switch, or rename branches without explicit approval.
- Never run destructive Git operations such as reset, rebase, clean, or force-push without explicit approval.
- Do not modify Git remotes, repository settings, release tags, or GitHub Actions workflows unless specifically approved.
- The product owner performs commits and pushes manually.
- Do not claim that changes are committed or pushed.

## 4. Scope control

- Work on one feature at a time.
- Do not make unrelated cleanup, formatting sweeps, refactors, or dependency upgrades.
- Preserve existing behavior, architecture, navigation, and business logic unless the approved task requires a change.
- Before adding a feature, search the project for an existing implementation or equivalent component.
- Prefer small, reversible changes.
- If the requested implementation requires expanding scope, stop and explain why before proceeding.

## 5. Android and Kotlin engineering

- Use idiomatic Kotlin and Compose.
- Prefer stable AndroidX, Kotlin, Compose, and Material APIs compatible with the project's actual toolchain.
- Do not introduce alpha, beta, deprecated, or experimental APIs unless explicitly approved or technically necessary and discussed first.
- Verify dependency and plugin compatibility before proposing version changes.
- Do not upgrade the toolchain or dependencies as incidental cleanup.
- Follow existing naming, package, formatting, and architectural conventions.
- Keep composables focused; move business logic out of UI composables.
- Use lifecycle-aware collection for UI state where appropriate.
- Handle coroutine cancellation and errors correctly.
- Avoid unnecessary dependencies and abstractions.

## 6. Financial correctness and privacy

- Never use `Float` or `Double` for money storage or financial calculations.
- Follow the integer minor-unit rules in `PROJECT_SPEC.md`.
- Keep financial calculations in testable non-UI code.
- Ensure income, expense, opening balance, budgets, and date-range semantics remain consistent.
- Do not log sensitive transaction information.
- Do not add network calls, analytics, ads, account sign-in, or cloud storage without explicit approval.
- Preserve user data during schema changes and provide appropriate Room migrations.

## 7. UI and design

- Follow `UI_UX_GUIDELINES.md`.
- Use Material 3 Expressive direction while prioritizing stable APIs.
- Prefer native Android interaction patterns, clear hierarchy, accessible controls, and consistent spacing.
- Include meaningful loading, empty, validation, and error states.
- Do not invent a new design language or introduce decorative UI that reduces clarity.
- Avoid hardcoded dimensions when a consistent design token or existing project convention is available.

## 8. Testing and verification

For each approved change:
- Add or update unit tests for business and financial logic.
- Add database tests for persistence, queries, and migrations when relevant.
- Add UI tests for important user flows when practical.
- Run the narrowest relevant test first, then broader checks as appropriate.
- Run the relevant Gradle build task if the environment allows it.
- If a command cannot run, state exactly what was not verified and why.
- Never claim a test passed unless it was actually executed successfully.

## 9. Communication format

Keep reports concise and structured:

- **Inspected:** relevant files and existing behavior.
- **Plan:** proposed implementation and affected files.
- **Approval needed:** decisions or scope requiring confirmation.
- **Implemented:** actual changes after approval.
- **Verification:** commands run and their results.
- **Risks / follow-up:** known limitations only.

Do not overwhelm the product owner with speculative alternatives. Recommend one sensible approach and explain meaningful trade-offs.

## 10. First task

When first opened in a repository, do not start coding. Read the project documents and inspect the repository. Then provide:

1. Your understanding of PaisaFlow and the MVP.
2. Repository and architecture assessment.
3. Requirements that are unclear, contradictory, or missing.
4. Proposed data model and financial calculation approach.
5. Proposed navigation and feature implementation sequence.
6. Dependency/toolchain compatibility observations.
7. Risks involving money precision, dates, data integrity, privacy, and migrations.
8. A small first implementation phase with affected files and tests.

Wait for explicit approval before modifying, creating, or deleting project files.

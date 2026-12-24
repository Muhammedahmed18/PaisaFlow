# PaisaFlow — UI/UX Guidelines

## 1. Design direction

PaisaFlow should feel like a polished, modern Android application built around Material 3 Expressive principles.

The experience should be:
- Calm and trustworthy.
- Clear rather than visually busy.
- Friendly without feeling childish.
- Efficient for frequent, everyday use.
- Consistent with native Android interaction patterns.

Use Material 3 Expressive as the design direction, but prefer stable APIs compatible with the project's actual dependency versions. Do not adopt experimental APIs without approval.

## 2. Core UX principles

1. **Clarity over decoration:** users should understand balances and spending at a glance.
2. **Fast entry:** adding a transaction should be a short, predictable flow.
3. **Visible context:** totals and charts must show the date range they represent.
4. **Safe destructive actions:** deleting transactions and changing opening balance require clear feedback and confirmation where appropriate.
5. **Useful empty states:** explain what the screen does and provide a relevant next action.
6. **Consistency:** use shared components, spacing, typography, and interaction patterns.
7. **Accessibility:** support screen readers, text scaling, sufficient contrast, and touch targets.

## 3. Information hierarchy

### Home
Prioritize:
1. Current balance.
2. Current-month income and expenses.
3. Account balances.
4. Recent transactions.
5. A clear add-transaction action.

Do not make decorative charts more prominent than essential financial information.

### History
- Make transactions easy to scan.
- Group by date when useful.
- Display amount and transaction type clearly.
- Make search and filters discoverable.
- Preserve the active filter context when navigating where practical.

### Insights
- Show the selected date range.
- Pair charts with readable labels and totals.
- Do not rely on color alone to communicate income versus expense.
- Provide an understandable empty state when there is insufficient data.

### Settings
- Group related preferences.
- Use clear descriptions for settings that affect financial calculations or stored data.
- Keep destructive or data-management actions separate from ordinary appearance preferences.

## 4. Visual system

Define reusable theme tokens rather than scattering literal values across screens.

The system should cover:
- Primary, secondary, tertiary, surface, background, outline, and error roles.
- Light and dark color schemes.
- Typography scale.
- Spacing scale.
- Shape and corner-radius scale.
- Elevation and tonal hierarchy.
- Standard icon sizing.
- Standard component heights and touch targets.

Choose a restrained, trustworthy palette. Income and expense may use distinct semantic colors, but all text and icons must remain legible in both themes. Never communicate financial meaning through color alone.

Do not finalize a brand palette or logo without reviewing the overall visual direction with the product owner.

## 5. Components and interaction

Prefer standard Material components when they meet the need. Create reusable custom components only when they provide a clear, repeated benefit.

Important shared patterns:
- Balance and summary cards.
- Transaction list item.
- Income/expense type selector.
- Amount input.
- Category selector.
- Date selector.
- Filter controls.
- Account selector and account balance item.
- Empty-state presentation.
- Confirmation and feedback patterns.

Inputs should have clear labels, validation, and appropriate keyboard types. Amount entry must avoid floating-point parsing and should provide a predictable PKR display format.

## 6. Transaction-entry experience

The add/edit transaction flow should:
- Make income versus expense unmistakable.
- Put amount entry first or otherwise make it the most prominent field.
- Show relevant categories for the selected transaction type.
- Make the date easy to inspect and change.
- Keep notes optional.
- Validate amount and required fields before saving.
- Prevent accidental duplicate submissions.
- Preserve user-entered values if validation fails.

After saving, provide clear confirmation and update affected summaries consistently.

## 7. Charts and financial communication

- Every chart must have a title and date range.
- Include labels, legends, or accessible descriptions as appropriate.
- Provide a textual summary for important chart data.
- Avoid misleading axes, unexplained percentages, and excessive precision.
- Handle zero values and empty datasets.
- Ensure chart totals reconcile with transaction history.
- Use consistent rules for rounding and currency formatting.

## 8. States and feedback

Design these states deliberately:
- First launch and onboarding.
- No transactions.
- No search results.
- No data for the selected period.
- Loading, if an operation genuinely requires it.
- Validation errors.
- Database or save errors.
- Delete confirmation.
- Successful save/update/delete feedback.

Do not show a blank screen when the user has no data. Explain what is missing and how to get started.

## 9. Navigation and responsive behavior

Initial navigation proposal:
- Home
- History
- Insights
- Settings

Use a clear primary action for adding a transaction. Keep navigation labels understandable and avoid unnecessary destinations in the MVP.

Support different Android screen sizes and orientations without clipping important financial information. Preserve sensible scrolling and keyboard behavior on forms.

## 10. Accessibility and localization

- Use semantic labels and meaningful content descriptions.
- Maintain sufficient contrast in light and dark themes.
- Support system font scaling.
- Use adequate touch targets.
- Do not encode meaning only through color, shape, or position.
- Format PKR consistently and avoid ambiguous date formats.
- Keep user-facing strings in resources for future localization.

## 11. Design review checklist

Before approving a screen:
- Is the most important information immediately clear?
- Is the date range visible for period totals?
- Are income and expense distinguishable without relying only on color?
- Does the screen have a useful empty state?
- Are loading, validation, and error states covered?
- Does it work in light and dark themes?
- Does it support accessibility and larger text?
- Does it follow existing components and design tokens?
- Is any visual element distracting or unnecessary?

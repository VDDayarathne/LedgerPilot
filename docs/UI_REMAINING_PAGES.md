# Remaining-page UI verification — 2026-12-14

The screenshot correction has been extended to the remaining implemented routes. PageHeader now supplies task-based compact headings and updates loaded detail titles. Shared operational typography, tables, buttons, disclosure summaries and responsive form spacing replace inconsistent screen-level presentation. The overview is a workflow directory with live organization/ledger context instead of oversized setup cards. Expense configuration separates policies from classification while preserving hidden form drafts; People & roles guards invitation drafts and hides stale records on fetch errors. Theme controls synchronize between the sidebar and mobile drawer. Unknown routes now explain recovery rather than silently redirecting.

## Browser coverage

| Route family | Desktop | Mobile | Interaction checked |
| --- | --- | --- | --- |
| Overview | 1440 x 1000 | narrow 319px plus 390px workspace checks | Workflow links and real ledger context |
| Ledger setup | 1440 x 1000 | 390 x 844 | Chart table; add-account dialog open/cancel |
| Document inbox/review | 1440 x 1000 | narrow 319px | Multipage invoice review, review-fields anchor, source metadata, read-only evidence |
| Expense list/new/detail | 1440 x 1000 | 390 x 844 | Source selection, draft guard/discard, history tab; no new financial mutation |
| Expense settings | 1440 x 1000 | 390 x 844 | Policy/classification tabs, Home/End, category draft retained across tabs then cleared |
| Journal list/new/detail | 1440 x 1000 | 390 x 844 | Existing approved sources and posted journal, visible balance, tabs; no posting |
| Bank list/workspace | 1440 x 1000 | 390 x 844 | Transactions/import/history tabs, existing records and disclosure totals |
| Import review | 1440 x 1000 | 390 x 844 | Existing conflict preview, blocked commit explanation; no import commit |
| Reconciliation match/history | 1440 x 1000 | 390 x 844 | Existing capacities, split-to-single-column layout and immutable saved group; no matching mutation |
| Reports | 1440 x 1000 | 390 x 844 | Actual posted totals, line/stacked chart selector |
| People & roles | 1440 x 1000 | 390 x 844 | Member sorting, invitation draft navigation warning/discard; no invitation or access change |
| Registration/recovery/verification/invitation | 1440 x 1000 | 390 x 844 | Forms and missing-token recovery states; no new credentials or account creation |
| Session expired/denied/unknown | desktop expired recovery and 1440px denied/unknown | 390 x 844 | Explicit headings and return links |

Measured mobile document widths stayed at or below the viewport on the checked operational/auth/recovery screens. Wide financial tables scroll inside their own region; tabs may scroll locally. Dark operational screens and light reports/people/auth/recovery were visually inspected. This is presentation/navigation regression coverage, not a new end-to-end financial lifecycle or authorization audit. Earlier domain integration coverage remains separate. No paid tool or deployment used.

## Verification commands

- `npm run build --prefix ledgerpilot-frontend`: pass.
- `npm run lint --prefix ledgerpilot-frontend`: pass.
- `node --test ledgerpilot-frontend/tests/*.test.mjs`: 4 pass (exact amount aggregation, invalid precision, chart coordinates, safe CSV).
- Agensi package/extracted-source tests and limitations are recorded separately in `distribution/AGENSI_LISTING.md`.

## Contracts and remaining boundaries

No schema migration, REST payload, authorization or financial rule was changed. All implemented route families were inspected with available local fixtures; valid email/reset/invitation token mutations and credential/security decisions were not executed as styling tests. Unsupported budgets, statutory reports and invoice lifecycle modules remain domain backlog, not fabricated screens. No public release is implied by the local UI pass.

Final regression also verified account/organization settings after the shared changes, sidebar/mobile-drawer theme labels staying synchronized, expense currency disclosure opening/closing, mobile sign-in and restoration of the existing demo session. No persistent invitation, policy, financial or credential mutation was used for these checks.

# Customizable financial dashboards and saved reports

Implemented locally, 2026-12-15. Open **Financial activity** in the workspace navigation.

## Usage and scope

Expand **Customize dashboard and save reports** to choose line/area/stacked charts, show/hide five supported widgets, and move widgets up/down. The DOM follows the saved order for keyboard/screen-reader access. At least one widget remains visible. Widgets show real posted debit/credit totals, monthly movements, debit allocation, largest account debit movements and the account movement/balance table.

Use **Always end in the current month** for a rolling six-month report, or disable it to choose a fixed ending month. Current month follows the browser's local calendar on opening/refresh. Accounting dates remain the original backend dates. **Save my dashboard** creates/updates the personal default opened next time. Enter a report name to **Save as new report**; select a saved report to reopen or update it. Opening a view explicitly refreshes backend data even when its dates match the previous view. Refresh also advances a rolling view after a month boundary.

Views belong to the current user in the current organization. They do not grant permissions or share financial data. Owners, accountants and viewers retain existing JOURNAL_READ access; admins, approvers and employees remain denied. Editing personal presentation preferences gives viewers no posting/setup authority. Route changes and leaving the page warn about unsaved layout/name changes; switching saved views confirms discarding edits. Concurrent stale saves/deletes return a conflict. Mutations prevent duplicate clicks and expose saving/success/error states.

Charts have exact textual values, monthly journal drill-down links and meaningful empty/error/loading states. **Export complete report** exports all account rows, six monthly totals and the overall total for the displayed snapshot, regardless of visible widgets or account table page. CSV text is formula-escaped and amounts retain their decimal strings. The shared account table retains its separate, explicitly labeled page/selection export. Journal links retain the existing underlying posted-line export.

## Migration and additive API contract

Liquibase changeset **014-report-views** adds report_views with tenant/user foreign keys, bounded presentation fields, timestamps/version and a tenant/owner-leading index. No posted entries, lines, numbers, accounting configuration or prior migration is modified. A verified encrypted local backup was taken while the backend was stopped before applying this migration to MySQL 8.0.44.

All endpoints are under `/api/v1/ledger` and require current JOURNAL_READ membership:

| Endpoint | Contract |
| --- | --- |
| GET `/report-views` | Bounded list of this user's definitions in this tenant, maximum 51 |
| POST `/report-views` | Create a Spec; 201/Location; one DASHBOARD and at most 50 REPORT views |
| PUT `/report-views/{id}` | `{definition: Spec, version: number}`; kind cannot change; stale version 409 |
| DELETE `/report-views/{id}?version=…` | Version-checked removal of a personal presentation definition; 204; audit retained |
| GET `/activity?endMonth=YYYY-MM` | `{endMonth,balance,months:[{label,from,to,balance}]}`; six months and overall exact trial balance in one REPEATABLE_READ transaction |

Spec: `{name,kind,endMonth,rolling,chart,widgets}`. Kind is DASHBOARD or REPORT; chart is line, area or stacked. Widgets are unique ordered IDs from metrics, trend, allocation, largest, accounts (1–5). Month bounds 2000-01 to 9998-12. Unknown request fields, unsupported widgets, invalid dates and arbitrary SQL/expressions are rejected. Other owners/tenants cannot list or mutate an ID. Safe audits record action/kind, not report names or financial contents. Existing error bodies and ledger endpoints are preserved.

## Changed files

- Backend `postings/application/ReportViews.java`: contracts, validation, personal scope, locking/versioning, audit and consistent activity query.
- Backend `postings/api/ReportViewController.java`: additive endpoints.
- Backend `postings/domain/ReportView.java`, `postings/persistence/ReportViewRepository.java`: scoped persistence.
- Backend `db/changelog/changes/014-report-views.yaml`, `db.changelog-master.yaml`: additive migration.
- Backend `ReportViewsIntegrationTests.java`: report and saved-view acceptance tests.
- Frontend `src/components/SavedReportControls.tsx`: shared saved-view/layout editor with confirmations/unsaved changes.
- Frontend `src/pages/Reports.tsx`: connected real activity snapshot, ordered widgets, fresh report opening and complete CSV.
- Frontend `src/components/ui/design-system.css`: responsive preference/editor styles using shared tokens.
- Documentation: this report, ADR 0012, README, ROADMAP, DYNAMIC_CONFIGURATION_ENGINE and IMPLEMENTATION_PROGRESS.

## Verification

- Cached Gradle 9.2.1 (wrapper unchanged at 9.7.1): `test` — **129 tests, zero failures/errors/skips** on H2/MySQL mode. Four new tests cover CRUD/stale versions/single dashboard/audit, tenant and same-tenant user isolation, viewer preference writes, denied employee/approver/admin reads/writes, invalid widgets/dates/extra SQL/kind changes, exact posted/reversal totals, empty periods and year-boundary intervals. Existing financial suites pass.
- Frontend `npm run build`, `npm run lint`, `node --test tests/*.test.mjs` — build/lint clean, **eight tests pass** for exact display/rule/CSV primitives.
- Local MySQL migration 014 and Hibernate schema validation succeeded; backend restarted on loopback8080.
- Browser: customized stacked chart, hid allocation, moved account table above largest movements, saved personal dashboard and named fixed-period report; reload restored dashboard choices; reopened/updated named report; unsaved drill-down navigation showed Keep editing/Discard changes and Keep editing retained edits.
- Downloaded complete CSV has four account rows, six monthly rows and the overall LKR debit/credit totals **708.00 / 708.00**, matching the live dashboard. Existing posted data was read only during browser acceptance.
- Final browser checks: keyboard month selection produced an empty period with exact zero totals; switching away from unsaved dates prompted before opening the saved dashboard; saved journal drill-down retained dates and Posted status. Delete confirmation was opened/cancelled in the browser (actual delete/version behavior is covered by automated tests). Final browser warning/error log was empty. The demo dashboard was restored to all five widgets in their original order with a line chart/current-month range; the synthetic named report remains available as a personal example.
- Desktop1440x900 and mobile390x844 inspected in light/dark themes; mobile document width375 within390viewport. Temporary viewport override reset.

## Limits and remaining work

This is a focused posted-activity dashboard/report slice. Six-month intervals and five trustworthy widgets are deliberate. There is no arbitrary SQL/formula builder, financial statement claim, shared organization dashboard, account-specific partial trial balance, scheduled delivery, budgets, AP/AR, profit/cash-flow inference or FX. Saved definitions are presentation preferences, not immutable report certifications; reruns use then-current authorized posted data. Deleting a preference has no recycle bin and uses a confirmation; accounting/audit evidence remains. A full isolated MySQL automated suite and production load/accessibility/security acceptance were not rerun for this increment. Hosting, paid tools and deployment remain deferred. See ADR 0012.

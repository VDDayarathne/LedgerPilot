# Phase 4 — Expenses and configurable approvals

Implemented locally on 2026-12-14. ADR [0003](decisions/0003-expenses-approval-workflows.md) defines the workflow decisions and bounds. This release creates no journal postings, payments, external messages, or paid service usage.

## Behavior

- Create an expense from a clean, reviewed document. Merchant, date, currency, subtotal, tax, and total come from the preserved review; the original is decrypted and its SHA-256 checked again at creation/submission.
- Configure account-mapped categories and optional departments; drafts also support project labels and up to 50 line allocations. Exact currency-aware decimal net/tax sums must equal the source. One expense per document; identical bytes in another document cannot support another submitted/approved claim.
- Lifecycle: `DRAFT → SUBMITTED → APPROVED`, with `REJECTED`/`CHANGES_REQUESTED` returning to a saved draft before resubmission. Editable/submitted claims may be cancelled; cancelled claims may be reopened. Submitted content requires withdrawal before editing. Approved content is immutable.
- Policies have immutable family revisions, explicit currency, inclusive minimum/exclusive maximum totals, optional category/department and UTC submission-date bounds, and numeric priority. Lowest number wins. Tied matches, no match, and unavailable quorum block submission with actionable errors.
- Up to five ordered stages select either a permitted role group or up to 20 named approvers, with an explicit vote quorum. Each stage allows parallel votes; subsequent stages wait. Submitters are excluded even if owners. Roles/membership are checked on every decision. A rejection or information request closes the attempt immediately.
- Resubmission freezes a new policy and expense snapshot; previous attempts, votes, comments, and financial/category mappings remain visible. Votes never carry forward. Every command requires an expense version; concurrent stale decisions return 409 and must be reloaded.
- Optional controlled delegation permits the original assignee to delegate/revoke a pending active slot. Delegates must be active tenant approvers, meet role-targeted stage requirements, and cannot be the submitter or already occupy another slot in that stage. One actor votes once per stage.
- In-app assignment/decision notifications have private recipient scopes and idempotent read status. Reminders run every 60 seconds, use per-policy intervals of 1–720 hours, and stop after 0–10 reminders, stage closure, or loss of recipient authority. They never send email/SMS.
- Workspace metrics group exact totals by currency; no FX conversion or mixed-currency sum is implied. List/search/status/category/department/date filters and approval/notification inboxes are paginated.

## Permissions

| Role | Read | Create/edit/submit | Assigned approval | Configure |
| --- | --- | --- | --- | --- |
| OWNER, ACCOUNTANT | Tenant expenses | Own claims only | Yes, never own claim | Yes |
| APPROVER | Tenant expenses | Own claims only | Yes, never own claim | No |
| EMPLOYEE | Own expenses | Own claims only | No | No |
| VIEWER | Tenant expenses | No | No | No |
| ADMIN | None | No | No | No |

Tenant isolation applies to source, category, department, policy, expense, task, run, history, notification, and ledger account references. Background reminders recheck tenant/membership state. Audit records complement the full expense event history.

## Migration and APIs

Append-only Liquibase changeset `004-expense-approvals` adds the composite reviewed-source key and nine tables: `expense_categories`, `expense_departments`, `expenses`, `approval_policies`, `approval_runs`, `approval_tasks`, `approval_votes`, `expense_events`, and `expense_notifications`. Same-tenant composite foreign keys, uniqueness, status/amount checks, and lookup indexes preserve integrity. Existing rows and changesets are retained. Correct forward rather than dropping financial history.

Routes under `/api/v1`:

| Route | Methods/purpose |
| --- | --- |
| `/expenses/configuration`, `/expenses/sources`, `/expenses/summary` | GET role-aware configuration, reviewed sources, exact metrics |
| `/expense-categories`, `/expense-departments` | POST create; PATCH `/{id}` name/state with version |
| `/expense-policies` | GET paginated revisions; POST publish/revise; PATCH `/{id}` latest-revision state |
| `/expenses` | GET filtered page; POST reviewed-source draft (same source/body returns existing draft) |
| `/expenses/{id}` | GET detail/runs/history; PUT own editable draft with version |
| `/expenses/{id}/submit`, `/cancel`, `/reopen` | POST lifecycle action with version and comment |
| `/expenses/{id}/decisions` | POST task, APPROVE/REJECT/REQUEST_INFO, version, comment |
| `/expenses/{id}/delegations` | POST task, target user (null revokes), version, comment |
| `/expense-approvals` | GET current assigned tasks |
| `/expense-notifications`, `/{id}/read` | GET own page; POST idempotent read |

Published v1 Page/error envelopes remain unchanged. Money is transmitted as strings. Unknown input properties, including client financial overrides, are rejected. Validation errors use the existing v1 format. Policy publication requires `definition`; revision additionally requires `replacesId` and `expectedVersion`. Policy state changes and draft/settings edits require `version`. No unreviewed OCR field is an expense financial input.

## Verification

- `scripts/verify.ps1 -UseCachedGradle`: backend integration/unit checks, frontend lint/TypeScript/production build, Python OCR tests, dependency consistency.
- MySQL run uses the isolated `ledgerpilot_test` schema and `LEDGERPILOT_TEST_DB_*` overrides described in [testing](testing/README.md). Never point verification at application data.
- 13 expense integration tests cover review/precision/source requirements, idempotency, roles and ownership, tenant-resource isolation, ordered and parallel quorum, self-approval, policy matching/bounds/conditions, policy revisions, rejection/information/edit/resubmission, delegation/revocation, membership changes, inactive dimensions, duplicate content, withdrawal/reopen, notifications/reminders, concurrent votes, and concurrent duplicate submissions.
- Existing document test fixtures explicitly make queued jobs due before immediate worker assertions to avoid clock/SQL precision boundary flakiness. Safety, lease fencing, and retry tests remain intact.
- Final browser evidence and suite totals are recorded in `IMPLEMENTATION_PROGRESS.md`.

## Local use and boundaries

Run backend/frontend/OCR using existing scripts. Expense screens are `/app/expenses`, `/app/expenses/new`, `/app/expenses/{id}`, and `/app/expense-settings`. A reviewed document links directly to draft creation. `scripts/seed-expense-demo.ps1` creates synthetic approver/finance identities and setup only through a localhost dev API with an in-memory mailbox; no workflow decision is seeded.

All mutations serialize using the tenant lock before the expense lock, favoring local/MVP correctness. The approver directory supports up to 200 organization members; at most 50 policies are active. History is append-only through application APIs. Scaling, recovery/retention, production threat testing, notification delivery, and deployment remain later work. Recurring expenses, budgets, full project entities, AP/AR, FX, posting/reversals, reconciliation, payment providers, and subscriptions are outside this phase. No production readiness or accounting compliance claim is made.

## Changed implementation areas

New backend `expenses/{api,application,domain,persistence}`; narrow reviewed-source/account/approver directory ports; expense permissions; changeset 004 and master include; `ExpenseWorkflowIntegrationTests`; deterministic document job fixtures and reminder test configuration. Frontend `pages/Expenses.tsx`, `App.tsx`, `App.css`, and the document-to-expense link. Local synthetic setup script, ADR 0003, and project/API/database/testing progress records describe the release.

## Visual workflow continuation — 2026-12-15

The original fixed-quorum policies remain backward compatible. The [visual workflow/routing extension](VISUAL_APPROVAL_WORKFLOWS.md) adds explicit ANY/ALL modes, bounded policy/stage conditions, shared backend previews and nullable per-attempt routing evidence in migration 012. The single visual workspace replaces the old policy authoring form; existing attempts, assignments and votes remain unchanged. See the continuation report for current contracts and verification.

# Phase 5 — Balanced journals, accountant posting and reversals

Local implementation, 2026-12-14. [ADR 0004](decisions/0004-reviewed-journal-posting.md) resolves module boundaries, posting authority, deterministic tax rules, retry behavior and FX limits. No paid service, real payment, external message, deployment or broker is introduced.

## Implemented workflow

Owners and accountants select an approved expense and prepare a journal from its approved run snapshot. Merchant, source line net/tax amounts, currency, category mapping, dimensions and approval run remain traceable. The draft supplies an accounting date, one expense/asset debit account per source line, an asset clearing/cash or liability payable credit account, tax treatment and reason. There is no client debit/credit/total input and no automatic posting.

- **Expensed tax:** debit each approved line's net plus tax to its selected cost account; credit total to the offset.
- **Recoverable tax:** debit approved net amounts to cost accounts, approved tax to the selected active recoverable tax definition's asset account, and credit the total to the offset. The configured percentage must match approved subtotal tax and each line tax after currency-aware HALF_EVEN rounding. Zero-value generated lines are omitted.
- All stored lines have exactly one positive debit or credit, use exact decimals, and balance exactly. Source financial values cannot be edited. No rounding plug or jurisdiction-specific tax entitlement is inferred.
- Posting is limited to source currency equal to organization base currency. Unsupported FX blocks with `FX_NOT_SUPPORTED`; rates/conversion remain later scope. Basic ledger reports do not imply statutory financial statements or tax advice.

Lifecycle: `DRAFT → READY_FOR_REVIEW → POSTED`, or draft/review → `REJECTED`. Rejected journals can be edited/resubmitted; ready journals must return to draft before edits. Every transition stores actor, comment and a complete journal snapshot. Only ACCOUNTANT has the distinct `JOURNAL_POST` permission. Owners can prepare/reject/request review but cannot post implicitly. Expense submitters cannot post their own expense journal or reversal. An accountant may prepare and explicitly review/post a different person's approved expense; a separate second accountant is not mandatory.

Posting rechecks the frozen approved source, deterministic line amounts/mappings, active accounts and tax definition, current open accounting period and exact balance. In one transaction it assigns a tenant-unique `JN-000001` sequence, fixes posted actor/time, appends history/audit and persists one durable outbox record. The pending outbox has no delivery consumer yet. Posted headers and lines remain unchanged through application APIs. Privileged journal detail, trial-balance and export reads are audited with identifiers/date bounds/counts, without exporting raw document contents into logs.

## Corrections and retries

A full reversal draft swaps the original debits/credits exactly, links the posted original and requires a reason/open accounting date. Reversal dates can be in a later open period when the original period is closed. Account activity is rechecked; an old tax definition need not remain active merely to reverse its already-posted amounts. The reversal itself needs explicit review and accountant posting. Posted originals stay POSTED with their original number, actor/time and line values; reversal state is derived through the linked record. Reversal-of-reversal and partial adjustment workflows are unsupported.

One reversal is allowed per original. Rejected reversal drafts can change date/reason and be reviewed again. A replacement expense journal generation is possible only after the full reversal is POSTED and the create request explicitly names the latest original via `replacesId`. This prevents a delayed ordinary create retry from accidentally making a replacement.

Commands acquire the tenant lock before journal locks under READ_COMMITTED, sharing the lock order used by period/account configuration and expense mutations. Aggregate versions reject stale edits/decisions. Identical create, posting and reversal retries return the existing semantic result; changed retries conflict. Source/generation, reversal link, journal number, line position and outbox event uniqueness add database safeguards. Posted journal numbers never change or get reused.

## Reports and UI

`/app/journals` shows paginated journals with state/date filters, reversal links, exact totals, a posted trial balance, and posted-line CSV export. `/app/journals/new?expenseId=...` selects approved evidence, explicit mappings and replacement intent. `/app/journals/{id}` supports draft editing, review/rejection/reopen, explicit posting, reversal creation/editing, source links and saved history. Approved expense detail links to journal preparation for owners/accountants. The server supplies action flags; all permissions and financial checks remain authoritative on the backend.

Trial balance groups posted debits/credits by account within inclusive accounting dates. It includes posted reversals and replacement generations, excludes all drafts/rejections, and reports both movements and debit/credit net balances. CSV has line-level source/journal/date/currency/account/debit/credit columns, quotes delimiters/newlines and escapes formula-leading text. Requests above 10,000 lines fail rather than silently truncating; use date filters to narrow them.

## API and migration

All routes are under `/api/v1` and preserve the existing v1 Page/error envelope. Money remains decimal strings. Every mutation requires an explicit version/comment or draft reason as applicable; unknown input fields are rejected.

| Route | Methods/purpose |
| --- | --- |
| `/journals/configuration` | GET base currency and role capabilities |
| `/journals/sources`, `/journals/sources/{expenseId}` | GET approved expense page / approved run snapshot |
| `/journals` | GET filtered page; POST `{expenseId,draft,replacesId?}` |
| `/journals/{id}` | GET detail/source/history; PUT `{draft,version}` for unposted expense drafts |
| `/journals/{id}/review`, `/reject`, `/reopen`, `/post` | POST `{version,comment}` |
| `/journals/{id}/reversals` | POST `{accountingDate,reason,version}` to create a full reversal draft |
| `/journals/{id}/reversal-draft` | PUT date/reason/version for an unposted reversal |
| `/ledger/trial-balance` | GET inclusive `fromDate`/`toDate` posted totals |
| `/ledger/journal-export` | GET bounded CSV attachment, `Cache-Control: no-store` |

Draft fields: `accountingDate`, `offsetAccountId`, `taxTreatment` (`EXPENSE` or `RECOVERABLE`), nullable `taxCodeId`, `lineAccountIds` (same order/count as approved source lines), `reason`.

Append-only changeset `005-journal-posting` adds a same-tenant tax key and five tables: `journals`, `journal_lines`, `journal_sequences`, `journal_events`, `journal_outbox`. Composite same-tenant source/run/account/journal/tax references, single-sided decimal line checks, posted-header consistency, source-generation/reversal/sequence uniqueness and indexes preserve integrity. It applies to existing data without deleting any prior rows. Recovery is corrective-forward; dropping accounting history is not an application rollback.

## Verification and changed files

`scripts/verify.ps1 -UseCachedGradle` runs backend tests, frontend lint/TypeScript/production build, 15 Python OCR tests and dependency checks. The same backend suite runs against H2 and isolated MySQL using `LEDGERPILOT_TEST_DB_*` per [testing/README.md](testing/README.md). The wrapper remains pinned; the installed verified cache is the local workaround.

`JournalIntegrationTests` adds 13 journeys covering exact gross/recoverable lines, source snapshots, review/rejection/reopen, stale commands, posting retries/outbox, immutable posted content, current period/account/tax controls, tenant/role/mapping isolation, unapproved sources, FX rejection, full reversal/open-period correction/replacement, concurrent posting/reversal/period closure, suspended/self-submitting accountants, unbalanced and balanced tampering, HALF_EVEN boundaries, safe CSV and posted/date-scoped trial balance. Shared expense journey helpers moved into `ExpenseTestFixture`; existing Phase 4 tests remain intact. Final totals/browser evidence are in `IMPLEMENTATION_PROGRESS.md`.

Implementation areas: new `postings/{api,application,domain,persistence}`; approved-snapshot expense and active ledger validation application ports; `authorization/{Permission,Role}`; changeset 005/master; journal tests/shared fixture; frontend `pages/Journals.tsx`, journal routes/navigation and approved-expense link; ADR 0004 and architecture/API/database/roadmap/testing/progress records. No new application dependencies or lockfile changes are needed.

Bank import/reconciliation remains Phase 6. Production MFA/security/load/backup/restore/retention, durable outbox delivery, FX, partial adjustments, statutory statements, integrations, payments, subscriptions and deployment remain later work. The local acceptance checks do not establish production readiness.

# Phase 6 — Bank CSV import and explicit reconciliation

Implemented and verified locally, 2026-12-14. [ADR 0005](decisions/0005-bank-import-reconciliation.md) defines matching semantics, role boundaries, duplicate handling and limits. No bank connection, real transfer, paid service, or automatic financial decision is introduced.

## Bank records and permissions

Create a virtual record for an existing bank/clearing asset ledger account. Store a display name and optional last four digits only, never a full account identifier. Currency and ledger mapping are immutable and limited to the organization base currency. One bank record per tenant ledger account prevents reconciling a posted line through multiple mappings. At most 100 bank records are supported locally.

OWNER and ACCOUNTANT can create/update bank records and preview/commit statements. Only ACCOUNTANT has the separate `RECONCILE` permission to confirm or unmatch groups; owners receive no implicit reconciliation authority. OWNER/ACCOUNTANT/VIEWER can inspect bank records, statements, matches and reports. ADMIN/APPROVER/EMPLOYEE cannot access bank financial data. Current user enabled state, tenant/membership and permission are checked on every tenant operation; disabled users with unexpired access tokens are now denied by the shared tenant authorization service and background checks.

Deactivating a bank record or its ledger account blocks new import/match work. Historical reads remain available. Accountants may unmatch historical groups after deactivation, since this changes allocation state without changing the ledger. Closed accounting periods do not block matching existing posted activity; reconciliation never posts accounting entries.

## Statement format and preservation

Use the downloadable canonical UTF-8 CSV template (optional BOM), with the exact header:

```csv
transactionId,date,description,reference,amount,currency
DEMO-001,2026-12-16,Synthetic movement,DEMO,-118.00,LKR
```

Each external ID is required and case-sensitive. Use valid ISO dates from 1900 onward, descriptions up to 500 characters, optional references up to 160 characters, signed decimal amounts without grouping separators, and the bank currency. Positive amounts mean incoming/debit to the bank asset; negative amounts mean outgoing/credit. Zero, unsupported currency, malformed/unterminated CSV, control characters, invalid UTF-8 and precision requiring rounding are rejected. Quoted commas, doubled quotes, embedded newlines and CRLF/LF are supported. Trim outer field whitespace and normalize quoted CRLF to LF while retaining the exact original bytes.

Bounds: 1 MiB, 1,000 data records per file, strict six columns and bounded fields. The CSV is parsed as inert text; there is no formula execution, OCR, provider call or active document parser. Original bytes are AES-GCM encrypted in the import row, with tenant/bank/hash authenticated context and SHA-256 integrity verification on download. `BANK_IMPORT_STORAGE_KEY` optionally supplies a separate base64 32-byte key; local default is `DOCUMENT_STORAGE_KEY`. Retain keys securely for recovery; production rotation/retention remains Phase 7. Source downloads are authenticated attachments with no-store/nosniff/sandbox headers. Raw statement content is never logged.

## Preview, duplicates and atomic commit

Uploading creates a preview only. A tenant/bank/file hash is the natural retry key; identical bytes return the existing preview or saved committed outcome. Every normalized row is classified against the file and existing bank transactions:

| Outcome | Behavior |
| --- | --- |
| NEW | Eligible to import after explicit commit |
| EXACT_DUPLICATE | Same external ID and canonical data; skipped without another transaction |
| POSSIBLE_DUPLICATE | Same date/description/reference/amount/currency under a different ID; requires explicit per-record acknowledgement and reason |
| CONFLICT | Same external ID with changed data; entire commit blocked |

External ID hashes avoid MySQL's default case-insensitive collation changing ID semantics. Hash framing prevents delimiter collisions in normalized payload fingerprints. Same-ID duplicates within a file are skipped after the first occurrence; changed same-ID payloads block all records, including preceding new rows.

Commit requires the import version, bank aggregate version, exact preview hash, the precisely acknowledged possible-duplicate record numbers, and a review reason. Reclassify under the tenant lock; changed classification or bank version requires a new review. Commit is atomic and preserves inserted/skipped/acknowledged outcomes and the actor/time/reason. Exact command retries return the original result; different commands against committed imports conflict. No import creates a journal or reconciliation automatically. There is no destructive source-row edit/delete endpoint.

## Reconciliation model

Eligible ledger evidence is a POSTED journal line on this bank's exact mapped asset account and currency, using signed `debit-credit`. Payable, tax and expense lines on other accounts, unposted journals, other banks/tenants and opposite directions cannot match. Posted original and reversal lines remain separate signed movements; posting a reversal does not erase a matched withdrawal. A refund may separately match its posted reversal inflow.

Date-window suggestions (default ±7 days, supported 1–90) inspect up to 200 posted bank lines, exclude fully consumed/opposite movements, and rank exact remaining amounts and date proximity, with advisory reference evidence. They never create matches. The ledger list exposes additional dates/pages when the suggestion window/pool is insufficient.

An accountant explicitly confirms up to 100 distinct bank-transaction/journal-line pairs in one group, with positive exact allocated amounts and a reason. Each pair consumes an equal amount on both sides. Multiple pairs support partial, one-to-many, many-to-one and many-to-many matching. No sign netting, FX, tolerance plug or silently rounded amount is allowed. Aggregate requested consumption must fit both bank and ledger remaining capacities across all active groups. Bank transaction status is derived from active allocations: UNMATCHED (zero consumed), PARTIAL (some remaining), RECONCILED (fully consumed). Ledger capacity is derived the same way.

Commands use tenant-first READ_COMMITTED locks, then the bank aggregate lock. Account versions change on imports, setup changes, confirmations and unmatching. Confirmation uses an actor-scoped `Idempotency-Key` plus a canonical command hash; exact retries reuse the group, conflicting key reuse fails. Concurrent confirmations cannot consume capacity twice. Each group preserves immutable allocations and confirmation actor/time/reason.

Unmatching requires the group version and a reason. It changes group state only, restores capacity, records the unmatching actor/time/reason and appends a saved event snapshot. Allocations, original confirmation, bank source and posted lines remain untouched. Exact unmatch retries are idempotent. A new confirmation uses a new key/group, preserving the old correction trail. Bank transaction links and journal links expose both evidence sources throughout history.

## Reporting and UI

Routes: `/app/banking` for bank setup; `/app/banking/{bank}` for transaction, posted bank line, import and match history tabs; `/imports/{id}` for duplicate review/commit/source download; `/match?transactionId=...` for suggestions and explicit allocation review; `/reconciliations/{id}` for saved allocations, unmatching and append-only snapshots.

Workspace totals distinguish incoming/outgoing, matched and remaining amounts, and unmatched/partial/reconciled counts. Bank value-date filters control transaction totals and reconciliation CSV; accounting dates filter the posted line list. Search and record lists are paginated. CSV export retains exact signed source/remaining amounts and positive consumed amounts, escaped description/reference/ID text, status and source provenance. Reports/export are bounded to 10,000 transactions and fail with an instruction to narrow dates rather than truncating. These are movement/allocation reports, not statement opening/closing-balance certification or statutory financial reports.

## API and schema

All routes use the established `/api/v1` Page/error format and string money. Unknown command properties are rejected. DTO validation uses existing 400 responses; semantic/state failures use 422/409 as appropriate.

| Route | Purpose |
| --- | --- |
| `/banking/configuration`, `/banking/csv-template` | GET role/base-currency flags and canonical template attachment |
| `/bank-accounts` | GET list; POST name/lastFour/currency/ledgerAccountId |
| `/bank-accounts/{bank}` | PATCH name/active/version |
| `/{bank}/imports` | GET page; POST multipart `file` to preview |
| `/{bank}/imports/{id}` | GET current classification or committed outcomes |
| `/{bank}/imports/{id}/commit` | POST version/bankVersion/previewHash/acknowledgedRows/reason |
| `/{bank}/imports/{id}/source` | GET preserved encrypted-original download after integrity check |
| `/{bank}/transactions`, `/{bank}/ledger-lines` | GET paginated scoped source/posted evidence with remaining capacities |
| `/{bank}/transactions/{id}/suggestions` | GET advisory date-window candidates |
| `/{bank}/reconciliations` | GET page; POST bankVersion/allocations/reason with Idempotency-Key |
| `/{bank}/reconciliations/{id}` | GET group and append-only saved snapshots |
| `/{bank}/reconciliations/{id}/unmatch` | POST group version/reason |
| `/{bank}/summary`, `/{bank}/export` | GET exact date-scoped movement report / safe CSV |

Table route prefixes `/{bank}/...` above mean `/bank-accounts/{bank}/...`. Each allocation contains transactionId, journalLineId and a positive amount string. Every resource and indirect reference is tenant/bank scoped; ledger reads cross the postings application port only. Privileged source, suggestion, history, report and export reads plus all financial mutations are audited with identifiers/counts, not raw financial payloads in logs.

Append-only changeset `006-bank-reconciliation` adds the composite journal-line key and six tables: `bank_accounts`, `bank_imports`, `bank_transactions`, `reconciliation_groups`, `match_allocations`, `reconciliation_events`. Composite tenant/bank source/group/transaction keys, same-tenant journal line references, source/hash/request uniqueness, amount/status/row bounds and indexes preserve integrity. Existing posted/source rows are retained; correction is forward through unmatch/reconcile, never destructive migration rollback.

## Verification and changed implementation

`BankCsvTests` has three parser journeys and `BankIntegrationTests` has 17 bank journeys. They cover encrypted and tamper-checked sources, canonical format/limits, replay and duplicate/conflict/acknowledgement handling, case-sensitive IDs, source/mapping/role/tenant isolation, disabled/demoted identities, posted account/direction constraints, advisory suggestions, partial/multi-item capacities, idempotency, unmatching/history, inactive/closed-period behavior, reversal semantics, report/CSV safety and concurrent preview/commit/confirmation. Shared journal setup helpers moved to `JournalTestFixture`; existing journal tests remain intact.

`scripts/verify.ps1 -UseCachedGradle` passed: 73 backend tests on H2, frontend lint/TypeScript/build, 15 OCR tests and `pip check`. The same 73 backend tests passed on isolated MySQL 8.0.44 using existing `LEDGERPILOT_TEST_DB_*` configuration. Browser acceptance covered normal/duplicate/conflicting imports, partial match/unmatch/full rematch, preserved history, posted bank-line capacity, original download hash equality, exact exported totals and both themes/mobile/desktop. Detailed evidence is recorded in [IMPLEMENTATION_PROGRESS.md](IMPLEMENTATION_PROGRESS.md). No paid dependency or container is needed. No unresolved test failures remain.

Changed files/areas: new `reconciliation/{api,application,domain,persistence}`; `accounting/application/LedgerService.java`, `postings/application/JournalService.java` and `postings/persistence/JournalLineRepository.java` application ports; `authorization/{Permission,Role,TenantAccessService}.java`; migration `006-bank-reconciliation.yaml`, master changelog, `application.properties` and `.env.example`; `BankCsvTests.java`, `BankIntegrationTests.java`, `JournalTestFixture.java` and extracted `JournalIntegrationTests.java` helpers; frontend `pages/Banking.tsx`, `App.tsx`, `pages/pages.tsx` and journal footer; `scripts/seed-bank-demo.ps1` and four synthetic `tests/fixtures/bank-phase6-*.csv` files; ADR 0005 and repository readmes/API/database/architecture/testing/roadmap/progress records. Earlier uncommitted phases and the pre-existing package-lock change were preserved.

Deferred: bank feeds/provider-specific CSV mapping, FX, settlement/payment initiation, opening/closing-balance certification, production scaling, MFA, recovery/retention, external outbox delivery, broader financial statements and deployment. Phase 7 acceptance remains required before production use. No commercial-readiness or accounting-compliance claim is made.

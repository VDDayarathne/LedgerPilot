# Database Design

## Conventions

- MySQL is the primary database; Liquibase owns every schema change.
- Tables and columns use `snake_case`; primary keys are UUIDs.
- Tenant-owned tables contain non-null `tenant_id` and tenant-leading indexes.
- Store instants as UTC `TIMESTAMP(6)`; use `DATE` for accounting dates.
- Monetary values use `DECIMAL(19,4)` plus a three-letter ISO currency code. Higher provider precision is normalized explicitly.
- Optimistically mutable aggregates contain a `version` column.
- Financial and audit history is retained through status changes, reversals, or superseding versions—not destructive edits.

## Core entities

Implemented Phase 3 tables are `documents`, `extraction_jobs`, `extraction_results`, and `document_reviews` in changeset 003. Jobs serve as the initial transactional outbox. Candidate/evidence JSON and reviewed snapshots are preserved with tenant-scoped references; original bytes are AES-GCM encrypted in local storage. See `../PHASE_3_DOCUMENTS_OCR.md` for actual fields, limits, states, and remaining production controls. Later conceptual business entities below remain planned.

Implemented Phase 2 physical tables are `ledger_accounts`, `accounting_periods`, and `tax_codes`, as defined in changeset 002. Accounts have immutable code/type and an active flag; periods preserve their inclusive date range and support audited closure; tax codes store a decimal percentage and a composite same-tenant account reference. The journal entities below remain conceptual. See `../DATABASE_DESIGN.md` for physical constraints and locking rules.

### Identity and tenancy

- `user_account`: identity, normalized email, status, timestamps.
- `organization`: name, base currency, timezone, fiscal settings, status.
- `membership`: tenant, user, role, status; unique `(tenant_id, user_id)`.
- `invitation`: organization, normalized email, role, token hash, expiry, status.
- `refresh_session`: user, token hash, expiry, revocation metadata.

### Documents and extraction

- `document`: organization, uploader, object key, original name, media type, byte size, SHA-256, scan status, processing status.
- `extraction_job`: document, attempt, state, provider, idempotency key, timestamps, error code.
- `extraction_result`: job, schema version, model/provider version, overall confidence, raw response reference, created timestamp.
- `extracted_field`: result, field path, normalized value, confidence, evidence locator, review state.

A hash supports duplicate detection but does not automatically prove two documents represent the same expense.

### Expenses and approvals

- `expense`: organization, submitter, document, merchant, expense date, currency, subtotal, tax, total, category/account hint, state, version.
- `expense_line`: expense, description, quantity, unit amount, net amount, tax amount, account hint.
- `approval_policy`: organization, name, version, conditions, active dates.
- `approval_step`: policy, ordinal, required role/approver rule.
- `approval_decision`: expense, step, actor, decision, comment, decided timestamp. Decisions are append-only.

### Accounting

- `account`: tenant, code, name, type, currency constraint, active flag; unique `(tenant_id, code)`.
- `accounting_period`: organization, start/end dates, state; periods do not overlap.
- `journal_entry`: organization, source type/id, accounting date, currency, status, description, posted_by/at, reversal link.
- `journal_line`: journal entry, account, debit, credit, description, dimensions.

Database checks require debit and credit to be non-negative and exactly one to be positive per line. Application logic and transactional posting require at least two lines and equal total debits and credits after currency rounding.

### Reconciliation and audit

- `bank_account`: organization, display name, masked identifier, currency, ledger account.
- `bank_import`: organization, bank account, file hash, state, imported_by/at.
- `bank_transaction`: import, stable external key, value date, amount, currency, description; uniqueness is scoped to bank account and provider key.
- `reconciliation_match`: bank transaction, journal line/entry, matched amount, status, actor, timestamps.
- `audit_event`: organization when applicable, actor, action, resource type/id, correlation id, timestamp, sanitized metadata.
- `outbox_event`: aggregate reference, event type, payload, created/published timestamps, attempts.

## Relationships and invariants

- Organization deletion is a controlled retention workflow; tenant financial rows do not cascade-delete.
- A document and every expense derived from it belong to the same organization.
- An approval policy snapshot/version used by an expense cannot be retroactively changed.
- A journal source is unique for its posting purpose, preventing duplicate posting.
- A posted journal and its lines are immutable; correction creates a reversal and replacement.
- Reconciled amounts cannot exceed the absolute bank transaction or eligible journal amount.
- Foreign keys between tenant-owned entities must also be verified as same-tenant in application logic; use composite constraints where practical.

## Migration rules

Phase 7 append-only changeset 007 adds global identity-owned `mfa_credentials` (encrypted user-bound TOTP seed, enabled/enrollment expiry, last used step, hashed one-use recovery codes, optimistic version) and a default-false `refresh_sessions.mfa_verified` flag. Changeset 008 is the MySQL-only forward boolean width correction required by Hibernate/JDBC validation. User locks serialize factor consumption and login/password changes; financial schemas/content remain unchanged. Enabling/disabling MFA revokes sessions. Full encrypted SQL plus private-object backups and separately held backup keys are verified in an isolated test schema; recovery revokes restored sessions and rolls migrations forward. See ADR 0006 and the operations runbook. Previously applied migrations are not edited.

Phase 6 changeset `006-bank-reconciliation` adds six tables (`bank_accounts`, `bank_imports`, `bank_transactions`, `reconciliation_groups`, `match_allocations`, `reconciliation_events`) and a same-tenant journal-line key. Raw CSV is AES-GCM encrypted in a bounded LONGBLOB; normalized/source metadata are immutable. File hash, case-sensitive external-ID hash, actor/request keys and allocation-pair uniqueness protect replay/duplicates. Composite tenant/bank foreign keys protect import/transaction/group relationships; ledger lines remain in the postings module and are read through an application port. Active group allocations derive matched/remaining states without mutating sources. Tenant-first READ_COMMITTED locks plus bank/group versions protect capacity against concurrent imports/confirmation/unmatching. See ADR 0005 and the Phase 6 report. No prior migration or financial record is deleted.

Phase 5 changeset `005-journal-posting` adds `journals`, `journal_lines`, `journal_sequences`, `journal_events`, `journal_outbox` and a composite tax key. Journals retain approved expense/run references, source JSON, mappings, kind/generation, reversal/replacement links, version, and permanent posted number/actor/time. Lines have exact one-sided debit/credit checks and same-tenant account/journal keys. Source generation, reversal, number and outbox event keys are unique. Journal commands share the existing tenant configuration lock to serialize posting with period/account changes. Posted content is immutable through application APIs; corrections append reversals and explicit replacement generations. Outbox records commit with posting and stay pending until a later consumer exists. See ADR 0004 and the Phase 5 report.

Phase 4 changeset `004-expense-approvals` adds nine tenant-owned configuration, expense, workflow, vote, history, and notification tables plus the reviewed-source composite key. [The Phase 4 report](../PHASE_4_EXPENSES_APPROVALS.md) and ADR 0003 define constraints and bounds. Expense lines are bounded JSON value objects with validated decimal sums inside the aggregate; indexed relational totals and dimensions support the workspace. Tenant-first command locks and aggregate versions serialize competing submissions/decisions. Source document uniqueness, tenant composite foreign keys, distinct slot/actor vote constraints, and notification dedupe keys provide database safeguards. Old runs and events are retained on edits/resubmission. Shared exact currency arithmetic lives in `common.domain.Money`.

- Changesets are append-only, uniquely identified, and safe for an existing populated database.
- Add non-null columns through staged backfill when needed.
- Destructive changes require a documented compatibility window and backup/restore plan.
- Production profiles set Hibernate schema validation only; automatic DDL is forbidden.

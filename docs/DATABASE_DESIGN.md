# Database design index

The canonical conceptual model and migration rules are [database/DATABASE_DESIGN.md](database/DATABASE_DESIGN.md).

## Implemented schema

Phase 1 has `users`, `tenants`, `memberships`, `invitations`, `refresh_sessions`, `one_time_tokens`, and `audit_events`.

Changeset `002-ledger-foundation` adds:

| Table | Tenant ownership | Constraints and relationships |
| --- | --- | --- |
| `ledger_accounts` | Non-null `tenant_id` | Tenant FK; unique tenant/code and tenant/id; enum type check; immutable code/type |
| `accounting_periods` | Non-null `tenant_id` | Tenant FK; unique tenant/start; end >= start check; application serializes overlap validation |
| `tax_codes` | Non-null `tenant_id` | Tenant FK; composite tenant/account FK; unique tenant/code; DECIMAL(7,4) rate between 0 and 100 |

Each new table has UTC timestamps and an optimistic version. Accounts and tax codes are deactivated, never deleted by these APIs. Period dates are immutable; closure changes require reasons in append-only audit events. Tenant-leading indexes support account status/search, period date checks, and tax listing.

MySQL cannot express arbitrary period range exclusion with a simple unique index. Non-overlap is enforced transactionally through a tenant row lock and READ_COMMITTED reads. All callers that create periods must use the application service.

Changeset 003 adds `documents`, `extraction_jobs`, `extraction_results`, and `document_reviews`, with tenant/resource foreign keys. Documents carry uploader/hash/media/storage references, safety/workflow states, optimistic version, and actor-scoped upload idempotency. Jobs carry attempts, availability, lease token/expiry, actor, and stable error code. Results preserve versioned JSON evidence; reviews preserve exact confirmed snapshots and source extraction references. Original binaries are encrypted on disk, not stored in MySQL. See the Phase 3 report.

No journal, expense, invoice-business-workflow, budget, or bank tables are implemented yet. `Money` is an in-process exact arithmetic primitive; future stored financial amounts follow DECIMAL(19,4) plus currency.

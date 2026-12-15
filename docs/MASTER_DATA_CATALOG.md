# Master data catalog — first implementation slice

## Existing owned records, reused

| Data | Owner and current UI |
| --- | --- |
| Organizations/members | tenant module; Organization / People & roles |
| Accounts, periods and tax mappings | accounting module; Ledger setup |
| Expense categories/departments | expenses module; Expense settings |
| Versioned conditional approval policies | expenses module; Expense settings |
| Bank ledger mappings | reconciliation module; Banking |

## New reference catalogs

`/app/master-data` and `/api/v1/master-data` add BRANCH, COST_CENTER, PROJECT, PAYMENT_TERM and DOCUMENT_TYPE records. A bounded kind enum and typed relational columns avoid a generic financial JSON store. Organization records have immutable kind/code, name, description, optional branch, payment days, effective dates, active state and optimistic version. Payment days apply only to payment terms. Projects/cost centers can reference a branch in the same tenant; active children require an active parent and compatible effective dates. Branch deactivation/date changes are blocked while active children reference it.

System document labels INVOICE and RECEIPT are immutable read-only defaults available to every organization. Tenant document labels with matching codes are explicit organization overrides. This catalog does not expand supported upload media types or change scanner controls. Branch/project/cost center records are not yet wired into expense policy/form assignment; existing project labels and departments retain their contracts. That integration belongs to dynamic forms/rules, not a silent migration of existing expense evidence.

Owner/admin can manage; all active organization members can read reference catalogs. This does not grant employees access to other people's financial documents or accountant-only posting/reconciliation. There is no platform-admin UI, no system-default mutation endpoint and no delete endpoint. Deactivation retains records and snapshots. No real master data is seeded or inferred.

## Contracts and persistence

Migration 009 creates master_records and master_history with tenant-leading indexes, uniqueness, constraints and same-tenant relationship/history foreign keys. Writes serialize on the existing tenant lock, audit transactionally, and preserve an immutable snapshot per successful version. A stale update returns 409; unknown/foreign IDs return 404; unsupported sort/page and relationship/date validation fail without mutation.

Endpoints: GET /catalog, GET /?kind=&q=&state=&page=&size=&sort=, POST /, GET /{id}, PUT /{id}, GET /{id}/history and POST /import. Import accepts an object with 1–100 validated create records and commits all or none. Existing codes, including inactive ones, reject import; no upsert or destructive replacement. Pagination size is bounded to 100; sort allowlist is code/name/active/updatedAt with stable ID tie-breaker. UI export is the shared formula-safe CSV export for this page or selection. Import currently uses a reviewed JSON file, not a full mapping/import center; that UX remains a later improvement.

No accounting schema, financial state transition or existing REST payload was changed. Core financial calculations and immutable posted records remain in their established modules.

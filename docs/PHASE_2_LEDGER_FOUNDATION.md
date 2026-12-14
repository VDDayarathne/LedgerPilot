# Phase 2: Account setup and ledger foundation

## User workflow

After selecting an organization, OWNER and ACCOUNTANT can open **Ledger setup**. Add the business's accounts with stable codes and classifications. Add non-overlapping periods. Create recoverable-input or payable-output tax codes mapped to active accounts. Search/filter the chart, rename or deactivate accounts, and close/reopen a period with an audit reason. VIEWER has read access; other roles do not receive ledger access implicitly.

The overview and setup metrics come from the backend. No expense totals, revenue, cash balances, or financial statements are inferred from setup counts.

## HTTP contract

Bearer JWT authentication and a selected active tenant are required. Tenant identifiers are resolved server-side. All paths below start with `/api/v1/ledger`.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/summary` | Currency, total/active accounts, open periods, active tax codes, setup write permission |
| GET | `/accounts?q=&type=&active=&page=0&size=50` | Search/filter tenant accounts, sorted by code |
| GET | `/accounts/{id}` | Read one account; other-tenant IDs return 404 |
| POST | `/accounts` | Create immutable code/type and initial active account |
| PUT | `/accounts/{id}` | Rename/change status with `version` |
| GET | `/periods?page=0&size=50` | Periods sorted by start descending |
| POST | `/periods` | Create inclusive non-overlapping date range |
| GET | `/periods/check?date=2026-12-14` | Setup-manager preflight: return covering open period or reject |
| PATCH | `/periods/{id}` | Change `closed` with `reason` and `version` |
| GET | `/tax-codes?page=0&size=50` | Tax definitions sorted by code |
| POST | `/tax-codes` | Create immutable rate/treatment/account mapping |
| PATCH | `/tax-codes/{id}` | Change `active` with `version` |

Creation returns 201 with Location; updates return the current resource and version. Page sizes range from 1 to 200. Lists retain the implemented v1 Spring Page body (`content`, `totalElements`, `totalPages`, `number`, `size`). Arbitrary sort fields are not accepted. Codes are unique per tenant, so retries cannot duplicate the same account or tax definition. General Idempotency-Key replay storage is not implemented; clients must reconcile conflict responses.

Example account command:

```json
{"code":"5000","name":"Office and operations","type":"EXPENSE"}
```

Account update:

```json
{"name":"Office operations","active":true,"version":0}
```

Period command:

```json
{"name":"December 2026","startDate":"2026-12-01","endDate":"2026-12-31"}
```

Tax command uses a decimal string, not a JSON floating-point number:

```json
{"code":"DEMO_INPUT","name":"Illustrative input tax","rate":"18.0000","accountId":"<same-tenant-active-asset-id>","recoverable":true}
```

The example is test configuration, not a statement of applicable tax law. Configure actual treatment separately for each business.

## Validation and errors

The existing structured v1 errors contain `timestamp`, `status`, `code`, `message`, `path`, and `fields`. Unknown JSON fields and malformed dates/types return 400. Domain validation returns 422. Unauthorized roles return 403, concealed resources 404, duplicates/overlap/status conflicts/stale versions 409. See ADR 0001 for the explicit resolution of the future conventions versus implemented v1 format.

Important codes: `ACCOUNT_CODE_EXISTS`, `ACCOUNT_IN_USE`, `ACCOUNT_INACTIVE`, `PERIOD_OVERLAP`, `PERIOD_CLOSED`, `PERIOD_MISSING`, `PERIOD_STATE_UNCHANGED`, `INVALID_PERIOD`, `INVALID_TAX_RATE`, `INVALID_TAX_ACCOUNT`, `TAX_CODE_EXISTS`, `STALE_VERSION`, `LEDGER_RESOURCE_NOT_FOUND`, `INVALID_PAGE`, `INVALID_REQUEST`.

## Persistence and concurrency

Changeset 002 creates `ledger_accounts`, `accounting_periods`, and `tax_codes`. All have tenant foreign keys, indexes, timestamps, and optimistic versions. The tax/account relationship is composite on tenant and account ID. No data deletion endpoint exists.

Application writes acquire a tenant lock through the tenant module application boundary. READ_COMMITTED ensures checks after waiting observe the previous writer's committed changes on MySQL. Updates also compare submitted versions. Audit records commit atomically with the mutation. The concurrent-period regression requires exactly one 201 winner and one 409 loser.

## Boundaries

No journal entry, posted balance, expense, or tax filing is created by setup. `requireOpenPeriod` is a validation port for future posting; it does not itself post or reserve a period. Phase 5 must hold appropriate locks across period/account validation and posting in a single transaction. Historical tax rates are preserved by creating new definitions, not overwriting rates in use.

Amounts use BigDecimal with currency-specific minor units and HALF_EVEN calculation rounding. Source input never rounds silently. Unsupported precision, mixed-currency addition, excess storage magnitude, and invalid percentage rates are rejected.

# ADR 0012 — Private report definitions over a consistent posted-ledger snapshot

Accepted locally, 2026-12-15.

Keep saved dashboard/report preferences inside the postings capability, alongside their actual financial consumer. Persist only a bounded typed presentation definition: six-month ending month, fixed/current-month choice, chart style and ordered widget allowlist. One personal dashboard and at most 50 personal reports per tenant/user. No stored totals, SQL, expressions, arbitrary queries or new financial formulas.

All endpoints require current JOURNAL_READ authority, including preference mutations. VIEWER may edit personal presentation preferences without gaining any financial mutation authority. Every resource lookup requires tenant, current actor and ID; other users/tenants receive 404 for guessed IDs. Mutations serialize on the existing tenant operation lock, enforce versions and emit sanitized audit events. Deleting a presentation preference does not delete financial evidence.

The activity endpoint wraps the existing exact trial-balance application service in one REPEATABLE_READ transaction so six monthly aggregates and their total use one MySQL snapshot. It includes posted reversals and never reinterprets movements as income, profit, cash flow or budgets. Legacy trial-balance/export contracts remain unchanged. Backend amounts remain decimal strings; frontend BigInt is used for geometry ratios, never floating-point financial calculations.

Migration 014 adds only report_views and an owner/tenant-leading index; no financial rows are rewritten. Shared organization dashboards, report schedules, general query builders, statements/FX and unsupported business-domain widgets remain separate increments. No new dependencies, paid tools, hosting or deployment.

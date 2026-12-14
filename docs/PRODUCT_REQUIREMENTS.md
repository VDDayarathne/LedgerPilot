# LedgerPilot product requirements

The canonical MVP requirements are [requirements/PRD.md](requirements/PRD.md). The master execution prompt expands the long-term vision; it does not make unimplemented modules available.

## Delivery requirements

1. Preserve the working React/Vite frontend and Spring Boot backend, adding complete verified workflows in dependency order.
2. Authenticate users and enforce active membership and permissions for every organization operation.
3. Build account/period/tax setup before document capture, expenses, approvals, posting, and reconciliation.
4. Use actual organization data in dashboards and assistance. An empty financial module must explain its state rather than invent transactions.
5. Preserve decimal precision, accounting history, tenant ownership, explicit approvals, and audit trails.
6. Keep deployment, purchases, paid OCR/LLM services, paid storage, and live payment onboarding deferred. This execution has a zero-spend constraint.
7. Require backend verification for future PayHere notifications. Never treat a browser redirect as payment confirmation.
8. Verify business rules through tests and actual local user workflows before changing a milestone to DONE.

## Expanded long-term backlog

Supplier bills and customer invoices must distinguish payable from receivable. Future releases add vendor/customer profiles, recurring expenses and invoices, configurable sequential/parallel approvals, departments/projects, budgets, tax reporting, financial statements, exports, and a tenant-safe assistant with traceable source data. Subscription plans and PayHere remain a later release, without live charges during development.

The existing PRD intentionally excludes full receivables and autonomous payments from the MVP. The master prompt's receivables and subscriptions are tracked as post-MVP scope rather than silently changing that boundary. No AI output may authorize payments or accounting postings.

## Current acceptance

Phase 2 must prove tenant-scoped accounts, non-overlapping accounting periods, active-account tax mapping, exact money calculations, restricted setup writes, stale-update rejection, and concurrency behavior against MySQL. The UI must show real data, usable empty/error/loading states, filtering, pagination, and accessible confirmation dialogs.

# LedgerPilot project analysis

Reviewed 2026-12-14 in `D:\New folder\LedgerPilot`.

## Repository and applications

The repository is a Spring Boot 4.1.1 / Java 21 modular monolith and a React 19 / TypeScript / Vite 8 client. MySQL, Hibernate validation, Liquibase, Spring Security, Axios, React Router, and Tailwind are established. Phase 3 adds the Python/FastAPI local OCR service, encrypted private originals, durable jobs, and human review. There is no Next.js app, broker, Redis cache, remote object-store integration, or deployment stack. Retain Vite rather than replacing a working client to match a technology suggestion in the master prompt.

Existing modules are identity, authentication, authorization, tenants, and audit. The new accounting module adds account setup, periods, tax mappings, and an exact money primitive. It does not yet post transactions. HTTP DTOs separate persistence entities from the new ledger API. All new financial repositories scope resource queries to the authenticated tenant.

## Capability inventory

| Capability | State | Evidence / limitation |
| --- | --- | --- |
| Registration, email verification, recovery, sessions | Implemented | Phase 1 integration suite; local dev mailbox; SMTP requires external configuration |
| Organizations, roles, memberships, invitations | Implemented | Phase 1 integration suite; real database loading regressions fixed this iteration |
| Audit events | Implemented backend | Ledger changes audited transactionally; audit browser UI remains pending |
| Chart of accounts | Implemented | Create, name/status edits, immutable codes/types, tenant-scoped search and pagination |
| Accounting periods | Implemented | Inclusive non-overlap, close/reopen with reason, version checks, open-date validation |
| Tax mapping | Implemented foundation | Explicit user-configured rate and active asset/liability mapping; no tax filing or jurisdiction rules |
| Branding and themes | Implemented foundation | Original SVG mark, favicon, shared tokens, responsive shell, theme persistence |
| Dashboard | Setup overview and expense workspace | Real scoped counts and per-currency expense totals; no invented balances or AI insights |
| Expenses, policies, approvals | Implemented locally | Phase 4; reviewed-source drafts/allocations, conditional policy revisions, ordered/parallel quorum, resubmission, delegation, private reminders/history; posting remains separate |
| Uploads, OCR, FastAPI, document review | Implemented locally | Phase 3; encrypted originals, scanned bounded input, CPU OCR, evidence, exact human-confirmed snapshot; broader accuracy/sandbox/production gates remain |
| Journals, posting, full reversals/replacements | Implemented locally | Phase 5; approved-source base-currency drafts, explicit accountant posting, immutable numbered content, pending outbox, trial balance and safe CSV. FX/statutory statements remain later scope |
| Bank import/reconciliation | Implemented locally | Phase 6; encrypted canonical CSV, reviewed duplicates, explicit partial/multi-item allocation, unmatch/history and safe reports; feeds/FX/balance certification deferred |
| Vendors, customers, invoices, budgets | Missing | Expanded product backlog |
| Subscription enforcement, PayHere | Missing | Deferred; no merchant account, paid service, or live payment configured |
| Production deployment and hardening | Missing | Requires production acceptance work; no deployment performed |

## Local environment findings

MySQL 8.0 is available on port 3308, while the committed sample defaults to 3306. The local `ledgerpilot` development schema and separate `ledgerpilot_test` schema were created without removing data. Local credentials and a randomly generated JWT secret are in the ignored backend `.env`. No secrets belong in these documents.

Java's default environment pointed to JDK 19, but Java 21 is installed. The new PowerShell scripts select Java 21. The pinned Gradle 9.7.1 wrapper could not complete because a distribution lock was held. Verified execution used already installed Gradle 9.2.1 through an explicit `-UseCachedGradle` switch; the wrapper pin was preserved. Package dependencies were already installed. The existing user change to `package-lock.json` was preserved.

## Defects addressed

- Organization/member response mapping could access lazy relationships after the service transaction; test configuration had masked this with open-in-view enabled.
- Invitation preview incorrectly requested a database write lock in a read-only transaction.
- Initial session restoration did not share the request interceptor's refresh single-flight, allowing duplicate refresh rotation under StrictMode.
- The local CORS configuration omitted the IPv4 development origin.
- Old duplicate CSS overrode theme colors; consolidated styles now use shared tokens.
- Ledger writes serialize tenant configuration and use READ_COMMITTED, so a waiting transaction sees newly committed period/account changes on MySQL.
- Default database passwords and a shared JWT signing fallback were removed; signing secret length is validated at startup.

## Remaining debt

Local MFA/session revocation, a threat model, posted accounting/reconciliation and encrypted isolated restoration evidence now exist; see Phases 5–7. A distributed rate limiter, durable external mail, generalized idempotency store, coordinated RFC 9457 migration, full published OpenAPI contract and production-infrastructure acceptance remain later work. See the roadmap. Do not describe this repository as a finished commercial SaaS.

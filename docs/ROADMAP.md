# Roadmap

Status values: `PLANNED`, `IN PROGRESS`, `DONE`, `BLOCKED`. A phase is `DONE` only when all acceptance criteria and verification are complete.

## Planning foundation (`DONE`)

Deliverables: logical monorepo structure, permanent agent instructions, product boundaries, architecture, database model, API/security/accounting/AI conventions, and phased roadmap.

Acceptance criteria:

- required directories and governing documents exist and cross-reference consistently;
- ownership boundaries between backend, web, and AI service are explicit;
- tenant, financial, AI, migration, testing, and no-container constraints are recorded;
- secrets and local artifacts are ignored and configuration keys are exemplified.

## Application Phase 1 — Identity and tenant foundation (`DONE`)

Dependencies: planning foundation.

Scope: Spring Boot/MySQL/Liquibase baseline, users, sessions, organizations, memberships, invitations, role/permission enforcement, audit foundation, and web authentication shell.

Acceptance evidence is recorded in `docs/IMPLEMENTATION_PROGRESS.md`: migrations and application context validate; authentication, refresh rotation, tenant isolation, authorization, invitations, ownership safeguards, and audit integration tests pass; frontend lint and production build pass.

## Application Phase 2 — Account setup and ledger foundation (`DONE`)

Dependencies: Application Phase 1.

Scope: chart of accounts, accounting periods, tax/account mappings, deterministic money primitives, and tenant-scoped account administration.

Acceptance criteria: account and period migrations validate on MySQL; all records are tenant-scoped; money uses decimal arithmetic; closed-period and account-status rules are tested; authorization and cross-tenant tests pass.

Completed 2026-12-14. Changeset 002 and the accounting module implement accounts, periods, tax mappings, exact money, live setup metrics, and the responsive themed setup UI. All 13 tests pass on H2 and MySQL 8.0.44. Browser verification covered session restoration, account creation/editing/search, tax creation, audited period close/reopen, organization listing/settings/member loading, light/dark themes, and 390px/1440px layouts. The final mobile document width equals the available width (375px with a 390px viewport and scrollbar); table and navigation overflow stay inside their regions. A fresh result tab had no warning/error console entries. See `IMPLEMENTATION_PROGRESS.md`, `PHASE_2_LEDGER_FOUNDATION.md`, ADR 0001, and `testing/README.md`.

## Application Phase 3 — Document intake and local OCR (`DONE`)

Dependencies: Application Phases 1–2.

Scope: private storage abstraction, safe upload, document/job model, outbox worker, FastAPI service, OCR adapter, versioned extraction contract, status UI, and manual review.

Acceptance criteria: supported documents process asynchronously; unsafe/oversized uploads fail safely; retries are idempotent; evidence/confidence are visible; outages allow retry/manual entry; contract and tenant tests pass.

Completed for the local workflow on 2026-12-14. Changeset 003 adds encrypted-original metadata, durable lease-fenced jobs, immutable extraction versions, and reviewed snapshots. H2/MySQL backend suites pass (27 tests); the local Python suite passes (15 tests), including real PNG/JPEG/PDF OCR. Browser verification covered upload, quarantine-to-clean processing, PDF/image evidence, safe original download with matching SHA-256, image preview, field correction, duplicate acknowledgement, saved review, mobile/desktop layout, and both themes. OCR remains advisory, and no expense/journal is created. ADR 0002 and `PHASE_3_DOCUMENTS_OCR.md` define limits. Broad OCR accuracy, OS sandboxing, retention/key recovery, and other production gates remain Phase 7 work; no commercial-readiness claim is made.

## Application Phase 4 — Expenses and approvals (`DONE`)

Dependencies: Application Phases 1–3.

Scope: expense lifecycle, line items, policy validation, versioned approval workflows, categories, duplicate warnings, and review UI.

Acceptance criteria: state transitions and permissions are enforced; material edits invalidate approvals; self-approval policy is enforced; concurrent and cross-tenant tests pass; audit history is complete.

Completed locally 2026-12-14. Changeset 004, reviewed-source expenses, exact line allocations, categories/departments/project labels, immutable conditional policy revisions, sequential/parallel quorum, controlled delegation, private notifications/reminders, and full attempt/event snapshots are implemented. Forty backend tests pass on H2 and MySQL (13 expense journeys, including concurrent votes and duplicate submissions); frontend lint/build and 15 OCR tests pass. Browser verification completed PDF-to-draft-to-submission, information request/edit/resubmission, independent approver/accountant decisions, policy revision without historical changes, notification reads, source traceability, and mobile/desktop themes. See `PHASE_4_EXPENSES_APPROVALS.md`, ADR 0003, and the progress record. Approval creates no posting/payment. Production and expanded backlog remain later phases.

## Application Phase 5 — Accounting and posting (`DONE`)

Dependencies: Application Phases 2 and 4.

Scope: chart of accounts, periods, tax mappings, balanced draft generation, accountant review, posting, reversals, and exports.

Acceptance criteria: all journals balance deterministically; duplicate posting is impossible; closed-period and account rules hold; posted records are immutable; reversal, rounding, concurrency, and authorization tests pass.

Completed locally 2026-12-14. Changeset 005 and the `postings` capability implement approved-source balanced drafts, explicit accountant review/posting, immutable tenant numbering and posted content, full reversals, explicit replacement generations, history/audit and durable pending outbox, trial balance and safe CSV. Fifty-three backend tests pass on H2 and MySQL (13 journal journeys including concurrent posting/reversal/period closure and tamper/rounding controls); frontend checks and 15 OCR tests pass. Browser verification posted JN-000001, its full reversal JN-000002 and replacement JN-000003, verified date-scoped zero/net trial balance, and parsed the downloaded CSV with exact totals. Both themes/mobile/desktop were inspected. See `PHASE_5_JOURNALS_POSTING.md`, ADR 0004 and the progress record. FX conversion, expanded/statutory statements, partial adjustments, outbox delivery and production acceptance remain explicit later scope. No money or payment service was used.

## Application Phase 6 — Bank import and reconciliation (`DONE`)

Dependencies: Application Phase 5.

Scope: bank accounts, CSV import, duplicate detection, candidate matching, partial/multi-item confirmation, unmatching, and reconciliation reporting.

Acceptance criteria: re-import is idempotent; suggestions never auto-confirm; matched amounts balance; history survives unmatching; tenant and malformed-file tests pass.

Completed locally 2026-12-14. Changeset 006 and the reconciliation capability implement virtual bank records, encrypted canonical CSV previews, exact/possible/conflicting duplicate review, explicit partial/multi-item matches against posted bank lines, unmatching with preserved history and exact reports/CSV. All 73 backend tests pass on H2 and MySQL, including 17 bank journeys and three parser tests; frontend checks and 15 OCR tests pass. Browser acceptance verified import, exact duplicate skip, individual possible-duplicate acknowledgement, conflict blocking, partial match/unmatch/full rematch, eligible posted lines, history and downloaded CSV. Final synthetic totals are 241.00 outgoing, 118.00 matched and 123.00 unmatched. Both themes/mobile/desktop were inspected. See `PHASE_6_BANK_RECONCILIATION.md`, ADR 0005 and the progress record. No funds, bank connection or paid service was used. Provider mapping, FX, balance certification and production gates remain deferred.

## Application Phase 7 — Local production readiness (`DONE`)

Dependencies: Application Phases 1–6.

Scope under the user's local-only instruction: security hardening/MFA, dependency remediation, basic performance/accessibility review, local monitoring/alert exits, encrypted backups and isolated restore, threat model, retention/deletion/incident procedures and repeatable local release checks. ADR 0006 separates this from deployment acceptance.

Completed locally 2026-12-14. All 81 backend tests pass on H2 and MySQL; frontend lint/build, 15 OCR tests, ten backup safety checks and configured-secret checks pass. Current npm audit reports zero vulnerabilities and OSV reports zero affected packages among 148 Maven/Python entries. Migrations 007/008 applied successfully to the existing app schema. Encrypted SQL/object restore passed in 10.9 seconds with canonical dump/object hashes, revoked sessions and live decrypted-source/financial-history checks. A clone signing-key rotation rejected the old token and passed fresh login/recovery checks. Twenty healthy samples gave backend readiness p95 24.5 ms; the stopped-service drill produced failing alerts. Production-build browser checks passed session restoration, labeled MFA inputs/keyboard focus, both themes, 390px/1440px layouts and banking totals under CSP, with empty warning/error logs. See `PHASE_7_LOCAL_READINESS.md`, `operations/LOCAL_RUNBOOK.md`, `security/THREAT_MODEL.md` and progress evidence. No money was spent, and no hosted job/deployment was activated.

## Application Phase 7 — Launch and deployment acceptance (`PLANNED`, deferred)

Local blocker follow-up is **IN PROGRESS — Windows administrator action required**. JSON request limits and explicit live network verification are implemented/tested; 86 backend tests pass on H2/MySQL, and 15 MySQL configuration/listener safety checks pass. Both MySQL ports still bind wildcard because the current token cannot edit/restart the installed service. The reviewed candidate passes the real server parser, but actual apply/post-restart proof are pending. See `LOCAL_LAUNCH_BLOCKERS.md` and `operations/MYSQL_NETWORK_HARDENING.md`. Do not mark this local gate DONE or infer deployment approval.

Continuation: the reported fix was clarified as MySQL-root access; fresh live verification remains wildcard, and the backend was restarted successfully. PowerShell launcher/runtime diagnostics now make the required Windows action explicit. Windows parser resource containment, output bounds, child cleanup and credential-environment exclusion are implemented and pass 30 Python tests plus live signed OCR calls. Identity/egress isolation remain unimplemented and are explicit failing launch findings. No full OS-sandbox or launch-completion claim is made. See ADR 0007 and `operations/OCR_CONTAINMENT.md`.

Dependencies: local Phases 1–7 and explicit future launch scope.

Scope: target-infrastructure load/accessibility/security acceptance, OS sandbox and DB network administration, independent off-device backup/key custody, jurisdiction/hold-aware retention approval, real TLS/SMTP/secret management, hosted CI/CD and deployment. Paid hosting/deployment remain deferred by the user; no container or remote compute is activated.

Acceptance criteria: service-level targets are defined and observed; backup restore and incident drills pass; security baseline in `SECURITY.md` is satisfied; migrations and rollback procedure are rehearsed; production deployment is documented and approved.

## Expanded post-MVP backlog and spending boundary

The master prompt also requests supplier/customer invoicing, vendors/customers, departments/projects, recurring transactions, budgets, expanded statements/exports, a tenant-safe assistant, and subscriptions/PayHere. These are tracked as later scope rather than silently expanding completed MVP phases. No live payment integration, paid LLM/OCR, paid hosting/storage, purchase, or public deployment is authorized during this zero-spend execution. Free local implementation remains possible; payment activation and paid dependencies stay deferred.

## Change control

Mark individual criteria complete with evidence links in this file or a phase report. Scope changes require updates to the PRD and relevant domain documents; architectural changes require an ADR.

## UI/UX improvement programme — IN PROGRESS

Shared responsive navigation, dialog/table/form foundations, real posted-activity reports, guided expense drafts and detail workspaces are implemented in the first UI increment. Build/lint, financial-display unit checks and local desktop/mobile interaction checks pass. See [screen plan](UI_UX_SCREEN_PLAN.md) and [design system / verification / remaining work](UI_DESIGN_SYSTEM.md). Expanded server table queries, policy/matching refinements, autosave and vendor/invoice/budget domains remain open. This does not complete the local launch or production-accessibility gates.

### UI tables and OCR continuation

Server-side sorting and operational list table migrations are implemented and locally verified. Local OCR v3 supports equivalent labels, separate columns, sideways scans and multipage invoice evidence; review readiness and re-extraction are explicit. The existing incomplete transfer receipt gained date/total candidates without inventing tax or confirming a review. See [scope, contracts, tests and limits](UI_SORTING_OCR_REFINEMENTS.md). No migration, spending or deployment; the broader remaining UI/product and launch gates stay separate.

### Remaining implemented pages — local UI pass

Compact shared page headers and operational typography now cover the implemented route families; the overview is a workflow directory, expense configuration is tabbed with draft preservation, bank/expense summaries use disclosures, invitation drafts are guarded, theme controls synchronize, and unknown routes provide recovery. Desktop/mobile browser coverage and limits are recorded in [UI_REMAINING_PAGES.md](UI_REMAINING_PAGES.md). This closes this presentation/navigation slice, not the separate domain backlog or production accessibility/security gates. No contracts or migrations changed, spending or deployment occurred.

## Advanced dynamic SaaS programme — IN PROGRESS (2026-12-15)

Assessment/gap analysis and the first additive master-data slice are complete locally: branches, cost centers, projects, payment terms and document labels with tenant relationships, effective dates, audit snapshots, atomic imports and server tables. The presentation configuration foundation supports immutable drafts, preview, publish/deactivate, explicit revision restoration, scheduled dates and system → organization → personal precedence; the first actual consumer is master-data page size. Migrations 009/010 applied to local MySQL; 103 backend tests pass on H2, frontend lint/build and four display/CSV tests pass, and desktop/mobile browser CRUD/import/export/publication/inheritance checks passed. Test overrides were deactivated after verification. The full test suite was not rerun against an isolated MySQL test database in this increment.

Dynamic forms/rules, branch-aware consumers, visual workflow extensions, financial numbering/mapping, configurable dashboards/reports, templates/automation and advanced AI remain planned. Existing accounting/approval/OCR contracts and historical transactions were preserved. See [plan](DYNAMIC_CONFIGURATION_ENGINE.md) and [verification](DYNAMIC_FOUNDATION_VERIFICATION.md). This does not close separate local launch or production gates; no money, hosting or deployment was used.

### Configurable expense fields and conditional validation — DONE locally (2026-12-15)

The focused expense slice now provides a typed form builder, bounded AND/OR conditions, backend preview/explanations, immutable draft/publication history, explicit adoption for editable claims and submission validation using authoritative reviewed amounts. Submitted/approved snapshots preserve definitions, answers and validation evidence. Migration 011, 111 H2 backend tests, eight frontend tests, clean build/lint and real MySQL browser acceptance passed. Synthetic claims/forms were cancelled/deactivated after checking desktop/mobile layouts. See [contracts, changed files and evidence](EXPENSE_DYNAMIC_FIELDS.md), ADR 0009. General cross-domain forms/rule actions and the other dynamic programme phases remain open. No money or deployment was used.

### Visual approval workflows, routing and previews — DONE locally (2026-12-15)

The canonical visual builder now configures conditional policies/stages and ANY/ALL/fixed-quorum voting, reusing the bounded condition editor and existing runtime. One backend planner powers hypothetical and saved-draft previews plus actual submission. New run evidence freezes matching explanations, skipped/included stages, execution order and assignees; legacy attempts remain untouched. Migration 012, 117 H2 backend tests, clean frontend build/lint, eight frontend tests and real MySQL multi-role browser acceptance passed. The synthetic latest policy is inactive; its approved unposted test claim and earlier attempt are preserved. See [contracts, files and verification](VISUAL_APPROVAL_WORKFLOWS.md), ADR 0010. Deadline/escalation, branch/custom-answer routing and remaining programme phases are separate scope. No paid services or deployment.

### Financial configuration — journal numbering and account mapping slice DONE locally (2026-12-15)

Versioned formats preserve the existing monotonic tenant counter; allocation/collision checks and evidence commit with posting. Typed relational mapping rules match approved dimensions/date, require explicit application, and preserve pinned draft/posted/reversal evidence across later rule revisions. Migration 013, 125 H2 backend tests, eight frontend tests, build/lint and MySQL browser posting/reversal acceptance passed. The synthetic pair SYN-0005/JN-000006 has zero net account effect; default JN-/6 is restored without resetting the counter, test mapping rules are inactive, and prior postings remain intact. See [scope, files, contracts and evidence](FINANCIAL_CONFIGURATION.md), ADR 0011. Other document numbering, reset policies, FX and broader financial configuration remain separate scope. No money or deployment.

### Customizable dashboards and saved reports — DONE locally (2026-12-15)

Personal per-tenant dashboard defaults and named reports now persist ordered/visible widgets, chart styles and fixed/current-month six-month ranges. A consistent backend activity snapshot preserves exact posted/reversal arithmetic; saved views never cache financial totals or widen role permissions. Migration014, 129 passing H2 backend tests, clean frontend build/lint, eight frontend tests and MySQL desktop/mobile browser checks passed. See [contracts, changed files and evidence](CUSTOM_DASHBOARDS_SAVED_REPORTS.md), ADR0012. Shared dashboards, general queries/statements and scheduled delivery remain separate scope. No money or deployment.

### Local notification templates and automation — DONE locally (2026-12-15)

Six existing expense events now consume immutable tenant-specific plain-text templates and optional bounded delivery conditions. Real-expense previews send nothing; final messages and deduplicated dispatch outcomes preserve template evidence. Private inbox reads/counts recheck current expense visibility. Reminder candidates use tenant-first locks and existing submission-time limits. Migration015, 136 passing H2 backend tests, clean frontend build/lint, eight frontend tests and actual MySQL owner/approver desktop/mobile delivery/read/publication checks passed. The new synthetic claim is cancelled; default assignment delivery is restored as revision2. See [files, contracts, commands, evidence and boundaries](LOCAL_NOTIFICATION_AUTOMATION.md), ADR0013. External channels, broader automation and production gates remain deferred. No money or deployment.

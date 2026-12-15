# LedgerPilot

LedgerPilot is a production-oriented, multi-tenant business expense and accounting SaaS. The existing application is organized as a logical monorepo while preserving independently buildable frontend and backend projects.

## Repository structure

```text
ledgerpilot-backend/     Spring Boot modular-monolith API and business logic
ledgerpilot-frontend/    React, TypeScript, and Vite web client
ledgerpilot-ai-service/  Free local FastAPI safety/OCR service with CPU models
docs/                    Product, architecture, domain, API, and progress records
scripts/                 Repository-wide automation
tests/                   Future cross-application and end-to-end tests
infrastructure/          Deployment assets, deferred until the deployment phase
```

The application folder names and existing API behavior are stable. Do not relocate source code into a second `apps/` hierarchy.

## Development

Read [AGENTS.md](AGENTS.md) before making changes. It defines the required document order, architecture boundaries, financial safeguards, and completion checks.

Backend requirements and commands are in [ledgerpilot-backend/README.md](ledgerpilot-backend/README.md). Frontend requirements and commands are in [ledgerpilot-frontend/README.md](ledgerpilot-frontend/README.md).

Expense management and configurable approval workflows are available locally at [the expense workspace](http://127.0.0.1:5173/app/expenses). [Phase 4](docs/PHASE_4_EXPENSES_APPROVALS.md) covers reviewed-source drafts, exact allocations, conditional policy revisions, ordered/parallel stages, delegation, notifications, and preserved audit history. Approval remains separate from posting/payment. No paid services are required.

[Journals & posting](http://127.0.0.1:5173/app/journals) provides approved-source balanced drafts, accountant review/posting, immutable numbered entries, full reversals/replacements, posted trial balance and CSV. [Phase 5](docs/PHASE_5_JOURNALS_POSTING.md) records its rules and verification. [Banking & reconciliation](http://127.0.0.1:5173/app/banking) adds encrypted CSV import, reviewed duplicate detection, explicit partial/multi-item matching against posted bank lines, unmatching/history and safe CSV reports. [Phase 6](docs/PHASE_6_BANK_RECONCILIATION.md) records migration 006, contracts, permissions, verification and limits. No payment or paid dependency is involved.

## Local development on Windows

Requirements: Java 21 JDK, a Node version supported by Vite 8, npm, MySQL 8, Python 3.11/3.12, Poppler, and a working local scanner (existing Microsoft Defender on Windows; ClamAV elsewhere). No Docker or paid service is needed. Create a development database named `ledgerpilot`. Copy `ledgerpilot-backend/.env.example` to the ignored `.env` in that same folder and configure local DB credentials/port, a random JWT secret, an independent OCR shared secret, and a base64-encoded 32-byte `DOCUMENT_STORAGE_KEY`. This machine's MySQL uses port 3308. Preserve the storage key with backups; originals cannot be decrypted without it. Do not point development at production data.

Install the OCR service into its ignored virtual environment once:

```powershell
python -m venv ledgerpilot-ai-service/.venv
ledgerpilot-ai-service/.venv/Scripts/python.exe -m pip install -r ledgerpilot-ai-service/requirements.lock.txt
```

The lock file pins the verified runtime/test dependencies, including bundled CPU OCR models. Start in three terminals from the repository root:

```powershell
.\scripts\start-ocr.ps1
.\scripts\start-backend.ps1 -UseCachedGradle
.\scripts\start-frontend.ps1
```

Open [LedgerPilot locally](http://127.0.0.1:5173). The API is at `http://127.0.0.1:8080/api/v1`; health is `/actuator/health`. Local OCR listens at `http://127.0.0.1:8000`. The backend script uses the development-only mailbox, so SMTP and external email are unnecessary. Development accepts both localhost and 127.0.0.1 on port 5173; production still requires explicit origins.

`-UseCachedGradle` explicitly uses installed Gradle 9.2.1, verified on this machine. Omit it to use the repository's pinned 9.7.1 wrapper when its distribution is available. The script selects JDK 21 without modifying the system's default Java installation.

Optional repeatable local demo:

```powershell
.\scripts\seed-demo.ps1
```

It creates or reuses a local-only `LedgerPilot Demo Studio` organization, six starter accounts, and a December 2026 period. Demo sign-in: `local-review@ledgerpilot.example.test` / `Local review only! 2026`. These intentionally public test credentials must never be used for real data or deployment. Browser verification also created a travel account and an explicitly illustrative tax code in this demo organization. No official tax rates are seeded.

To create your own identity, register in the UI and inspect `GET /api/v1/dev/mailbox?email=...` for the verification token. This mailbox is confined to dev/test profiles. Production mail configuration is separate.

## Verification

```powershell
.\scripts\verify.ps1 -UseCachedGradle
```

This runs backend tests with H2, frontend lint/TypeScript/production build, Python OCR/safety tests (including actual PNG/JPEG/PDF recognition), and Python dependency checks. See [testing instructions](docs/testing/README.md) for the isolated MySQL test run. Core coverage includes tenant isolation, ownership, worker leases, review controls, safe files, exact money, periods, sessions, and invitation workflows.

## Current status

Implemented: identity/session security, organizations and memberships, invitations, fixed authorization, audit foundation, chart of accounts, accounting periods, tax mappings, exact money calculations, private document uploads, durable processing jobs, free local OCR, evidence and human document review, and a themed responsive client. See [implementation progress](docs/IMPLEMENTATION_PROGRESS.md) and [roadmap](docs/ROADMAP.md) for verification and pending acceptance work.

Expenses/approvals, base-currency journals/posting, trial balance, bank CSV imports and reconciliation are also implemented locally. The complete SaaS vision is still in development: production acceptance, expanded/statutory statements, budgets, invoice business workflows, assistant, subscriptions and PayHere remain pending. Document OCR recognizes invoice candidates; it is not an accounts-payable/receivable module. No public deployment or paid integration is configured.

## Documentation

- [Project analysis](docs/PROJECT_ANALYSIS.md), [product requirements](docs/PRODUCT_REQUIREMENTS.md), and [implementation roadmap](docs/IMPLEMENTATION_ROADMAP.md)
- [System architecture](docs/SYSTEM_ARCHITECTURE.md), [database design](docs/DATABASE_DESIGN.md), and [technical decisions](docs/TECHNICAL_DECISIONS.md)
- [Business rules](docs/BUSINESS_RULES.md), [security](docs/security/SECURITY.md), and [brand guidelines](docs/BRAND_GUIDELINES.md)
- [Ledger API and workflow](docs/PHASE_2_LEDGER_FOUNDATION.md), [identity API](docs/PHASE_1_AUTH_TENANCY.md)
- [Document inbox, local OCR, review, and safeguards](docs/PHASE_3_DOCUMENTS_OCR.md)

## Deployment boundary

The remaining [local launch blocker register](docs/LOCAL_LAUNCH_BLOCKERS.md) is explicit: MySQL's classic/X listeners remain wildcard until a Windows administrator applies the [reviewed fix](docs/operations/MYSQL_NETWORK_HARDENING.md). The current agent token is denied that access. `scripts/launch-check.ps1` includes the live network gate and currently fails; passing application tests do not clear it. JSON request bounds are now enforced before parsing, with 86 backend tests passing on H2/MySQL. No hosting or deployment is activated.

Phase 7 local security/operations are implemented: encrypted TOTP and recovery codes, immediate session revocation, fail-closed production configuration, patched dependencies, encrypted backup/isolated recovery, local monitoring and release checks. See [Phase 7](docs/PHASE_7_LOCAL_READINESS.md), [local runbook](docs/operations/LOCAL_RUNBOOK.md), and [threat model](docs/security/THREAT_MODEL.md). Run `scripts/release-check.ps1 -UseCachedGradle` for the repeatable local gate; stop the backend before forced builds and consistent backups. Backup archives/keys and recovery artifacts are ignored and owner-restricted. Preserve a separate secure copy of the backup key; no off-device copy or scheduled job is created.

Use HTTPS, externally supplied credentials/JWT secrets, secure cookies, explicit CORS, real SMTP, backups, MFA, security review, and the production acceptance checklist before deploying. The development mailbox and demo identity are not production features. Paid services, purchases, merchant onboarding, and public deployment are deferred under the current zero-spend instruction.

### Dynamic SaaS foundations

The [incremental configuration programme](docs/DYNAMIC_CONFIGURATION_ENGINE.md) adds **Master data** and **Workspace settings** to the signed-in navigation. Branches, cost centers, projects, payment terms and document labels have tenant-scoped administration and history. Versioned drafts/publications govern the first real presentation setting, master-data page size, with organization defaults and private personal overrides. See [verification and remaining phases](docs/DYNAMIC_FOUNDATION_VERIFICATION.md). No historical financial data was rewritten; the larger forms/rules/dashboard programme remains in progress.

Owners/accountants can now open **Expense settings → Configure expense forms & rules** to build typed custom fields, test conditional visibility/requirements, and publish immutable revisions. Expenses preserve submitted definitions/answers; editable claims explicitly adopt new requirements. [Usage, migration 011 and verification](docs/EXPENSE_DYNAMIC_FIELDS.md).

**Expense settings → Open visual workflow builder** now provides ordered stage cards, conditional routes, ANY/ALL/quorum voting and backend previews of matching/assignees. New attempts freeze their routing evidence, so published revisions do not change work in progress. [Usage, migration 012 and verification](docs/VISUAL_APPROVAL_WORKFLOWS.md).

**Journals & posting → Numbering & account mappings** adds versioned journal formats and typed mapping rules. The existing counter continues; posted journals retain their numbers and saved settings. Prepare/edit a draft to preview and explicitly apply a mapping rule. [Usage, migration 013 and verification](docs/FINANCIAL_CONFIGURATION.md).

**Financial activity → Customize dashboard and save reports** now saves personal widget layouts, chart styles and fixed/current-month report dates. Saved views rerun exact tenant-authorized posted data; complete CSV and journal drill-downs remain available. [Migration 014, contracts and verification](docs/CUSTOM_DASHBOARDS_SAVED_REPORTS.md).

**Expense settings → Configure notifications & automation** adds versioned plain-text in-app templates, exact conditional delivery, real-expense previews and dispatch history. Existing workflow recipients, policy reminder limits and tenant permissions remain authoritative. [Migration015, contracts, tests and remaining scope](docs/LOCAL_NOTIFICATION_AUTOMATION.md).

# Testing Strategy

Use unit tests for domain rules, integration tests for persistence/security/module boundaries, contract tests between backend and AI service, and end-to-end tests for critical user journeys.

Every tenant-owned feature requires positive access, unauthenticated, unauthorized-role, cross-tenant direct-ID, and cross-tenant indirect-reference coverage. Financial features also require balance, rounding, currency, idempotency, closed-period, reversal, and concurrency cases. AI tests use sanitized fixtures and assert schemas, evidence, confidence routing, retries, and the prohibition on autonomous approvals/postings.

CI will run formatting, linting, unit/integration tests, migration validation, dependency/secret/static checks, and relevant frontend accessibility checks once applications are bootstrapped.

## Local verification

From the repository root on Windows:

```powershell
.\scripts\verify.ps1 -UseCachedGradle
```

The explicit cached-Gradle switch uses verified installed Gradle 9.2.1 when the repository's 9.7.1 wrapper distribution is locked/unavailable. Omit the switch for normal wrapper use. Java 21 is selected by the script. The current backend suite has 27 tests: ten document integration tests, four untrusted-extraction contract tests, six ledger integration tests, three exact-money tests, three identity/browser-CORS journeys, and application context validation. The identity journey checks organization listing and invitation preview with open-in-view disabled.

Phase 3 extends the same script to run 15 Python tests, including actual CPU OCR of synthetic PNG, JPEG, and PDF sources, then `pip check`. Install `ledgerpilot-ai-service/requirements.lock.txt` in its `.venv` and make Poppler available first. Python tests also cover service HMAC/expiry/hash/replay/size controls, scanner failures, unsafe/oversized image and active/encrypted/page-limited PDF rejection, missing/ambiguous fields, arithmetic mismatch, and evidence preservation. Backend tests substitute explicit processing outcomes to isolate workflow/security/concurrency invariants; the separate real OCR tests and browser workflow verify the actual local engine/scanner path.

## MySQL integration verification

Create an isolated `ledgerpilot_test` database on a local MySQL 8 server. Grant a local test user rights only to that schema. Do not run these tests against production or the application development schema. Set credentials in the terminal without committing them:

```powershell
$env:LEDGERPILOT_TEST_DB_URL='jdbc:mysql://localhost:3308/ledgerpilot_test'
$env:LEDGERPILOT_TEST_DB_DRIVER='com.mysql.cj.jdbc.Driver'
$env:LEDGERPILOT_TEST_DB_USERNAME='<local-test-user>'
$env:LEDGERPILOT_TEST_DB_PASSWORD='<local-test-password>'
.\scripts\verify.ps1 -UseCachedGradle
```

The same tests and Liquibase changesets run on H2 by default and MySQL when these variables are present. `verify.ps1` refuses a database URL that does not name `ledgerpilot_test`. Clear the variables or use a fresh terminal to return to H2. Tests retain their generated data in the isolated MySQL test schema; no shared data is deleted.

Run builds/tests before starting the backend, or stop the development backend first. `--rerun-tasks` rewrites class output and must not run concurrently with backend startup from the same build directory.

## Browser acceptance

Launcher verification follow-up adds four native Windows PowerShell 5.1 bootstrap cases: current/alternate profile, missing runtime and hash mismatch. They run diagnostic-only, check exit/stage behavior and preserve installed MySQL option bytes. The application release script includes these checks. Real administrator applies log their own stages separately from test logs. These tests do not establish that live MySQL is loopback-only; current live verification still fails. No backend/frontend source change required a repeated application build in this follow-up.

OCR containment continuation: the full Python suite now passes **30 tests** on Windows. New cases exercise actual memory/CPU/process-count/output limits, descendant cleanup, failure while the parser is still suspended, excluded credential environment and real contained PNG/JPEG/PDF recognition. Live signed extraction calls also passed scanning and contained OCR. Health explicitly reports resource containment true but identity/egress isolation false; the launch gate must continue failing those open controls. The backend was restarted and ready; Java/frontend source did not change and the earlier 86-test backend baseline was not needlessly repeated. The reported MySQL fix was clarified as root-account access; both host listeners remain wildcard pending the Windows administrator action.

Local blocker follow-up: the application suite now passes **86 backend tests on H2 and MySQL**, including four JSON boundary tests and one HTTP integration journey. Declared/chunked/structured JSON limits, exact-byte boundaries, unchanged normal requests and multipart separation are verified. Live requests confirmed 413 for all oversized JSON modes and successful normal accountant login/tenant-scoped bank totals. `test-mysql-network.ps1` passes **15 safety checks**; installed `mysqld --validate-config` accepts the candidate. Actual service apply and post-restriction listener tests are blocked by Windows administrator permissions. `launch-check.ps1 -SkipBuild` must currently fail with `MYSQL_NETWORK_RESTRICTION_PENDING`; a passing application suite is not a passing launch gate. See [the blocker register](../LOCAL_LAUNCH_BLOCKERS.md).

Phase 7 local release gate: `scripts/release-check.ps1 -UseCachedGradle` passes **81 backend tests on H2**, and the isolated MySQL configuration passes the same 81 tests. Eight `SecurityReadinessTests` cover TOTP vectors/encryption/enrollment/replay/expiry, recovery single-use/concurrency, session revocation, factor-aware password change/reset/disable, privileged MFA enforcement, security headers/CORS/health and production setting rejection. Frontend lint/build, 15 OCR tests and dependency consistency pass after security updates. Current npm/OSV checks report zero findings (148 Maven/Python entries); this is point-in-time evidence. `test-operations.ps1` passes ten backup safety checks and `check-secrets.ps1` passes its explicitly limited configured-secret/private-key inventory.

Live Phase 7 drills: isolated full MySQL/private-object restore in 10.87 seconds; canonical SQL and all object hashes match; restored sessions revoked. `verify-recovery.ps1` boots against the clone and verifies decrypted PDF/CSV hashes, review/approval/posting/correction history and 241.00/118.00/123.00 bank totals. `test-key-rotation.ps1` rejects a pre-rotation clone JWT and repeats fresh login/recovery checks. Monitoring fails during stopped-service outage and passes twenty healthy samples at readiness p95 24.47 ms. Built-app browser checks verify session restoration, labeled MFA/second-factor controls, keyboard focus, light/dark and 390px/1440px layouts, bank totals and empty warning/error logs under CSP. Factor-changing mutations are exercised through API/integration tests; existing demo credentials are unchanged. The original workspace is restored. See [Phase 7](../PHASE_7_LOCAL_READINESS.md) and [runbook](../operations/LOCAL_RUNBOOK.md). Production-scale load, WCAG conformance, independent penetration testing and real deployment remain unclaimed.

Use the local seeded demo organization. Verify login and full-page session restoration, organization switching/listing, account creation/editing/search, periods with close/reopen reasons, tax mapping, and role-restricted APIs. Check both light and dark themes, 390px mobile width and desktop layout, keyboard-visible focus, accessible table/dialog structure, and console errors. Theme changes and sample tax definitions do not imply any financial posting.

Phase 4 adds `ExpenseWorkflowIntegrationTests` (13 journeys): reviewed-source/precision/replay checks, roles/ownership/tenant isolation, policy conditions and revisions, sequential/parallel quorum, self-approval, request-information/rejection/edit/resubmission, controlled delegation/revocation, changed/suspended memberships, duplicate claims, withdrawal/reopen, notifications/reminders, concurrent votes, and concurrent duplicate submissions. Local browser acceptance covered policy creation/revision, PDF-to-draft-to-submission, information request and new attempt, two independent approvals, history/snapshots/source links, notification reads, and both themes at desktop/mobile widths. See [the Phase 4 report](../PHASE_4_EXPENSES_APPROVALS.md).

Phase 5 adds 13 `JournalIntegrationTests` journeys. The final suite passes 53 tests on both H2 and MySQL, including approved-source gross/recoverable balancing, exact rounding, review and immutable posting, tenant/permission/source isolation, closed/inactive controls, concurrent posting/reversal/period closure, posting retries/outbox, full reversal and explicit replacement, tamper rejection, safe CSV and date-scoped trial balance. Browser acceptance completed owner preparation/review request, accountant posting, full reversal/date edit/review/posting, explicit replacement/posting, source/history links, trial-balance cutoffs and CSV download. The downloaded eight lines across three journals sum exactly to 354.00 debits and credits. Both themes and 390px/1440px layouts were inspected. See [Phase 5](../PHASE_5_JOURNALS_POSTING.md) and the progress record.

Phase 6 adds 17 `BankIntegrationTests` journeys and three `BankCsvTests`; the full backend suite passes **73 tests on H2 and MySQL 8.0.44**. Coverage includes malformed/oversized/quoted CSV, encryption/integrity, exact/possible/conflicting and within-file duplicates, replay/stale previews, tenant/role/disabled-user/mapping isolation, posted-only evidence, direction/currency, partial/multi-item capacity, concurrent preview/commit/confirmation, idempotency, unmatch snapshots, reversal semantics and safe exact reports. `scripts/verify.ps1 -UseCachedGradle` also passes frontend lint/build, 15 OCR tests and `pip check`. Existing Python dependency deprecation warnings remain non-failing.

Browser acceptance used `scripts/seed-bank-demo.ps1` to prepare an independently approved synthetic expense and JN-000004 bank movement from an already-reviewed local PNG. Four `tests/fixtures/bank-phase6-*.csv` files exercise normal, exact duplicate, possible duplicate and conflict paths. Verified upload/commit, 50.00 partial allocation, reasoned unmatch with preserved snapshots, full 118.00 rematch, exact duplicate skip, acknowledgement-gated possible duplicate and blocked changed-ID payload. Final report/export: three transactions; one reconciled/two unmatched; outgoing 241.00, matched 118.00, remaining 123.00. The preserved original download matches source SHA-256. Both themes and 390px/1440px layouts were inspected with contained scrolling and empty warning/error logs. See [Phase 6](../PHASE_6_BANK_RECONCILIATION.md) and [progress](../IMPLEMENTATION_PROGRESS.md). Seeding is localhost/dev-mailbox only; no real messages or funds are sent.

The current verification does not prove payment verification or subscriptions: those modules are not implemented. Provider CSV mapping, bank feeds, FX conversion, statement closing-balance certification, journal partial adjustments, statutory statements and outbox delivery remain unsupported. OCR regression fixtures do not prove broad language/layout accuracy. Production load, accessibility conformance, OS sandboxing, penetration tests, retention, scanner evaluation, and backup restoration remain separate acceptance gates.


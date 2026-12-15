# Implementation Progress

## Current status

Latest continuation (2026-12-15): journal numbering and account mapping configuration are complete locally. Immutable format/rule revisions, explicit mapping application and saved journal evidence preserve posted history. Migration 013, 125 backend H2 tests, eight frontend tests, build/lint and real MySQL posting/full-reversal acceptance passed. Default numbering was restored and synthetic mapping rules deactivated; the counter remains monotonic. [Scope, changed files and verification](FINANCIAL_CONFIGURATION.md).

Latest continuation (2026-12-15): visual approval builder, conditional routing, ANY/ALL/fixed quorums and shared backend previews are complete locally. New attempts freeze original/executable route evidence; existing attempts are preserved. Migration 012 and a real multi-role browser approval after an in-flight policy revision passed; 117 backend H2 tests, eight frontend tests and build/lint pass. [Scope, files and evidence](VISUAL_APPROVAL_WORKFLOWS.md).

Latest continuation (2026-12-15): configurable expense fields and conditional validation are complete locally. Versioned typed definitions, AND/OR preview, draft adoption and authoritative submission checks preserve immutable approval evidence. 111 backend tests and eight frontend tests pass; build/lint and real MySQL migration/browser checks passed. [Scope, files, verification and remaining extensions](EXPENSE_DYNAMIC_FIELDS.md).

Latest feature increment (2026-12-15): core master catalogs and versioned presentation configuration are implemented and verified locally. 103 backend H2 tests, frontend build/lint and four display/CSV tests pass. Migrations 009/010 and live browser journeys passed against the local MySQL app. This is the first incremental delivery of the advanced architecture plan, not all ten phases. [Scope, files and evidence](DYNAMIC_FOUNDATION_VERIFICATION.md).

Latest launcher-verification continuation: after the user reported a Windows-administrator run, live bindings/listeners still remained wildcard and no fresh apply artifact appeared. Backend readiness was UP. Added a profile-independent, signed-runtime bootstrap and persistent launcher-stage logging; four compatibility/failure-path tests pass. MySQL is not marked fixed. See the administrator runbook and blocker register.

Current continuation: the reported fix was a MySQL-root action, not Windows service administration; fresh checks still show wildcard 3308/33060 listeners. The backend has been restarted and is ready. Windows OCR resource containment is now implemented with 30 Python tests passing, but parser identity/egress isolation and the MySQL Windows apply remain open. See [local blocker register](LOCAL_LAUNCH_BLOCKERS.md).

Latest follow-up: [local launch blockers](LOCAL_LAUNCH_BLOCKERS.md). Application tests now pass **86 backend tests on H2/MySQL**; JSON body limits and an explicit live MySQL network gate are added. **MySQL network restriction is still blocked by Windows administrator access**, with a parser-validated, safety-tested apply script ready. The earlier Phase 7 local milestone is historical; it does not mean this follow-up launch gate is green.

Phase 1 authentication, authorization, and shared-schema multi-tenancy is implemented end to end. A user can register, verify email, sign in, restore/refresh/logout sessions, create and select organizations, invite another verified user, accept once with the matching email, switch organizations, and administer membership access subject to fixed roles. The responsive React UI supports these flows, profile/password settings, permission-aware navigation, and session-expired/access-denied states.

- **Project foundation — completed:** Spring Boot 4.1.1/Java 21 backend, React 19/TypeScript/Vite frontend, MySQL/JPA/Liquibase persistence.
- **Phase 1 identity and sessions — completed:** registration, verification, login, current user, rotating refresh, replay-family revocation, logout/all sessions, recovery/reset, password change, and profile update.
- **Phase 1 tenancy and authorization — completed:** organization lifecycle, server-validated tenant selection, memberships, fixed permissions, invitations, membership status/role changes, ownership transfer, and tenant audit events.
- **Phase 1 frontend — completed:** all requested identity and organization administration pages plus coordinated single-flight refresh and protected routes.
- **Phase 2 ledger setup — completed:** tenant-scoped accounts, periods, tax mappings, exact money, and live setup UI, verified against H2, MySQL, and the browser.
- **Phase 3 documents and local OCR — completed locally:** encrypted uploads, fail-closed safety checks, durable lease-fenced jobs, CPU OCR, evidence, duplicate warnings, and validated human review. See the Phase 3 report and verification record below.
- **Phase 4 expenses and approvals — completed locally:** reviewed-source claims, categories/departments/project labels, exact line allocations, versioned conditional policies, sequential/parallel quorum, controlled delegation/revocation, comments/history, private notifications and bounded reminders. See [Phase 4](PHASE_4_EXPENSES_APPROVALS.md).
- **Phase 5 journals and posting — completed locally:** exact approved-source journals, accountant review/posting, immutable tenant numbering, linked full reversals and explicit replacements, transaction outbox, trial balance and safe CSV. See [Phase 5](PHASE_5_JOURNALS_POSTING.md).

- **Phase 6 bank imports and reconciliation — completed locally:** encrypted CSV originals, reviewed duplicate detection, explicit partial/multi-item matches against posted bank lines, unmatching/history and exact movement reports/CSV. See [Phase 6](PHASE_6_BANK_RECONCILIATION.md).

- **Phase 7 local readiness — completed locally:** encrypted TOTP/recovery, immediate session revocation, fail-closed production settings, dependency remediation, local monitoring/alerts, encrypted backups, isolated restore and live financial recovery, signing-key rotation drill, threat model and operations/release runbooks. See [Phase 7](PHASE_7_LOCAL_READINESS.md).

**Remaining:** launch/deployment acceptance is explicitly deferred, including paid hosting, independent off-device custody, production DB/OS/network/security/accessibility/load and jurisdiction-specific retention approval. Expanded statements, invoices/budgets, assistant, payments and subscriptions remain pending. This release supports base-currency posting/reconciliation; FX conversion remains deferred.

## 2026-12-14 — Local launch blocker follow-up (administrator action pending)

### Launcher-verification continuation

Fresh authoritative checks after the user reported running the `.cmd` as Administrator still showed classic/X `*` bindings, `::` listeners on 3308/33060, MySQL PID 6704 and unchanged option settings. There was no new apply artifact after the previous diagnostic run. The backend remained healthy, so it was not restarted unnecessarily. No claim of successful hardening was made from the user's report alone.

Found a launcher weakness: it searched only the executing account's USERPROFILE and Program Files for PowerShell, so another elevated profile could miss the existing runtime. Replaced that lookup with `mysql-admin-bootstrap.ps1`, compatible with native Windows PowerShell 5.1, plus an ignored local runtime path/hash record. It checks the executable name, expected hash, valid Microsoft signature and version 7.4+. It explicitly imports the native Windows security module, avoiding inherited module-path incompatibility. No runtime installation, execution-policy bypass or automatic elevation is introduced. The `.cmd` always records entry/exit; the bootstrap records non-secret stages and administrator status in `scripts/harden-mysql-last-run.log`. A missing or rejected runtime cannot silently close the window without a diagnostic.

Four `test-mysql-bootstrap.ps1` cases pass: native 5.1 dispatch, alternate profile, missing runtime and tampered hash. Diagnostic mode never applies, even under an administrator; tests use separate private logs and verify installed option bytes stay unchanged. Fifteen MySQL transformation/listener tests, configured-secret scan and whitespace checks also pass. The application/financial schema, backend and frontend sources were unchanged. Existing OCR containment remains in place. Modified files: `.cmd`, new bootstrap and test script, local ignored runtime record, `.gitignore`, application release-check integration and operations/blocker/progress/testing documentation. There is no schema migration or financial API contract change.

The updated launcher was prepared for one new administrator run so its actual result can be read directly, rather than repeatedly inferring success. Until a real apply and live loopback verification succeed, the network gate remains open; OCR identity/egress and independent acceptance gates also remain open. No spending, hosting, deployment, external message, commit or push occurred.

### Continuation: verification and OCR resource containment

The user reported running the administrator fix; authoritative SQL/listener checks still showed `bind_address=*`, `mysqlx_bind_address=*`, wildcard classic/X listeners and unchanged MySQL PID 6704. No post-apply result was inferred. The user clarified that they used the MySQL root account. The prepared host-file/service fix requires Windows administration. Added `harden-mysql-local.cmd` to select PowerShell 7.4+, preserve failure codes and keep the result visible, plus an early unsupported-runtime guard in the `.ps1`. Tests of Windows PowerShell 5.1 and the non-admin launcher rejected safely, with no installed-option changes or automatic UAC invocation. The backend was explicitly restarted to PID 32792 and readiness returned UP. No MySQL root credentials were requested or exposed.

Implemented `ledgerpilot_ocr/containment.py` and tests, wired the parser through it and added explicit health capabilities. Each Windows parser starts suspended, attaches to an unnamed Job Object, then resumes. Defaults enforce 1,536 MiB aggregate memory, four active processes, 90 seconds aggregate user CPU and 120 seconds wall time; retained stdout/stderr are limited to 2 MiB/64 KiB. Job close cleans descendants on success/failure/timeout; assignment/resume failures never execute an unrestricted fallback. Child environment excludes service/JWT/DB/storage credentials and PYTHONPATH. Malware scanning remains mandatory before parsing, and failures preserve quarantine/retry semantics.

**30 Python tests pass**, including actual OS memory/CPU/process-count/output limits, descendant cleanup, failure before parser execution, credential-environment exclusion and real PNG/JPEG/PDF OCR under containment. `pip check` passes. Live signed gateway calls passed scanning and contained OCR for all three source types with the original 118.00 total. The resource implementation needs no new dependency or administrator privilege on this host. The backend/financial DTOs, schema, Java source and frontend source were unchanged; the earlier 86-test H2/MySQL baseline is retained rather than described as a new run. Fifteen network safety tests, ten backup safety tests, configured-secret and whitespace checks pass.

This does **not** implement a low-privilege OS identity, filesystem isolation or network egress isolation. Health reports resource containment true and identity/network isolation false; `launch-check.ps1 -SkipBuild` records all three pending findings (MySQL binding, OCR identity, OCR egress) and fails. ADR 0007 and [containment runbook](operations/OCR_CONTAINMENT.md) record defaults, limitations and changed files. No money, remote job, deployment, external message, commit or push occurred. The task is not claimed fully complete while the live network and identity/egress gates remain open.

Identified both exposed server protocols: MySQL80 uses the installed `my.ini`, classic port 3308 and X Protocol 33060, both SQL bind values `*` and wildcard `::` listeners. The current SQL identity is localhost-scoped with only USAGE globally and grants on the application/test schemas. JDBC loopback access does not resolve the server exposure. Opening the option file for writing was denied, and the apply script rejected the non-elevated Windows token before any service/config change. The installed file hash remained unchanged. No UAC/privilege workaround or credential search was attempted. **The actual listener restriction and its post-restart test remain incomplete.**

Implemented review/apply tooling, strict option transformation and a live SQL/listener check. The candidate preserves unrelated sections/settings, restricts classic/X bindings and any active administrative binding, leaves a disabled admin interface disabled, rejects includes/duplicate server sections, and detects concurrent option-file changes. Installed `mysqld.exe --validate-config` accepted the candidate. **15 network safety checks pass.** Apply requires an administrator token and a verified backup, verifies service and optional backend process identities, quiesces the known backend when explicitly requested, makes a fresh encrypted snapshot, restarts only the named MySQL service and verifies live bindings/listeners. It retains the original option file and attempts rollback on failed apply/verification. These privileged apply/rollback paths are prepared but cannot be executed under the current token; they are not falsely marked end-to-end verified. See [administrator runbook](operations/MYSQL_NETWORK_HARDENING.md).

Closed an additional local HTTP memory boundary: `JsonBodyLimitFilter` bounds JSON before deserialization, including unknown-length/chunked and structured `application/*+json` requests. Default 262,144 bytes, configurable only within 1 KiB–1 MiB; multipart keeps separate limits. Oversized bodies return 413 `JSON_BODY_LIMIT` without reaching controllers or authentication parsing. Added four boundary tests and one MockMvc journey; all **86 backend tests pass on H2 and MySQL 8.0.44**. Frontend lint/TypeScript/build, **15 OCR tests**, `pip check`, **ten backup safety tests**, secret checks and `git diff --check` pass. Free current advisory checks remain clean: zero npm findings and zero affected packages among 148 Maven/Python entries. Existing Python deprecation warnings and Windows CRLF notices remain non-failing.

Live HTTP verification passed: oversized declared JSON, chunked JSON and chunked structured JSON each returned 413; normal synthetic accountant login, tenant selection and bank report reads succeeded with unchanged totals **241.00 outgoing / 118.00 matched / 123.00 remaining**. No financial mutation or schema migration was introduced. A new encrypted pre-change snapshot was verified (SHA-256 `06E957D15CC5339BAF5F721D4CF5A871ED01D05948458852086C02C4A61AB4AD`). The ordinary local backend was restarted after checks; OCR/frontend were preserved.

`launch-check.ps1 -SkipBuild` correctly records `passed=false`, `buildChecked=false`, `MYSQL_NETWORK_RESTRICTION_PENDING` and exits with failure. Application regression success cannot conceal a failed network gate. Remaining OS sandbox, independent backup/key destination, target infrastructure/load/accessibility, jurisdiction/hold-aware retention and independent security assessment are explicitly classified in the blocker register. No money, hosting/deployment, external message, remote job, commit or push occurred. Progress is not complete until a same-account administrator applies and verifies the prepared network restriction.

## 2026-12-14 — Phase 7 verified local delivery

Implemented encrypted TOTP seeds and hash-only one-use recovery codes, proof-based enrollment/enable/disable, factor-aware login/password reset/change, per-user locking/replay prevention and immediate server-session JWT revocation. Production privileged tenant access requires verified MFA. No demo user was silently enrolled or had credentials changed. Added correlation/audit propagation, safe security/error headers, bounded process-local authentication limits and password-byte validation, loopback binds, graceful shutdown, status-only readiness/liveness and fail-closed `prod` configuration. The web includes authenticator controls and second-factor inputs, plus a secured production-build preview with no inline scripts. ADR 0006 and the phase report list modified files/contracts and assumptions.

Migrations **007-security-readiness** and **008-security-boolean-alignment** add identity MFA/session state and a forward MySQL boolean-width correction; existing applied migrations and financial rows remain intact. Narrow dependency patches remediate current advisories: Jackson 3.1.7, Tomcat 11.0.25, Pillow 13.0.0, pytest 9.0.3 and compatible Node lockfile updates. No new runtime dependency, paid API or container was added. The original user lockfile changes were not reset.

Verification: `scripts/release-check.ps1 -UseCachedGradle` passed the local gate. **81 backend tests pass on H2 and isolated MySQL 8.0.44**, including eight new security journeys and all 73 prior financial/isolation/concurrency tests. Frontend lint, TypeScript and production build pass; **15 local OCR tests** still recognize PNG/JPEG/PDF correctly after Pillow upgrade; `pip check` passes. **Ten operations safety checks** cover round-trip encryption, wrong keys, tampering, truncated/invalid envelopes, path traversal, forbidden application/foreign restore targets, canonical schema and row-integrity checks. Configured-secret/private-key candidate-file checks and `git diff --check` pass. Two existing Python deprecation warnings and Windows LF/CRLF notices remain non-failing. Current free npm audit reports **zero vulnerabilities**; OSV reports **zero affected packages across 148 Maven/Python entries**. These are point-in-time advisory checks, not a penetration test.

Live recovery evidence: stopped the owned backend, produced an owner-restricted AES-GCM backup of app SQL, four private document objects, recovery secrets and manifest; archive SHA-256 **F5C91CBA85BADAE39C9D77EDC80504822F56DFB05DDCED68165F79B54ECF21BF**. The separate backup key is outside the archive. Restored only the explicitly disposable `ledgerpilot_test` schema, preserving its prior SQL encrypted; application schema was never a restore target. Canonical dump comparison and every object hash matched, and all restored sessions were revoked. Restore took **10.87 seconds**. The isolated loopback clone booted with migrations/schema validation, workers/reminders off, and passed `verify-recovery.ps1`: decrypted PDF and bank CSV hashes, saved reviews, approved expenses, four posted journals including reversal/replacement, both reconciliation groups and exact outgoing/matched/remaining **241.00 / 118.00 / 123.00**. Signing-key rotation on that clone rejected a pre-rotation token with 401, then fresh login and the same financial recovery checks passed. Keys/tokens were never printed. The clone was stopped and the ordinary backend restored.

Monitoring/incident evidence: stopped services produced NOT_READY alerts and a failing monitor exit. After startup, **20 healthy samples** had no alerts and readiness p95 **24.47 ms**. These are local health probes, not a production-load SLO. Browser testing used the built application under CSP/security headers: session restoration, labeled profile/MFA/second-factor controls, keyboard-visible enrollment-button focus, banking navigation/totals, light/dark themes and 390px/1440px layouts. Document widths were 375px/1425px excluding scrollbars, with contained navigation scrolling. Warning/error logs were empty. Factor-changing behavior was tested through isolated API/integration journeys; existing demo credentials were unchanged. Viewport/theme were restored and the original 5173 banking workspace left open.

The [runbook](operations/LOCAL_RUNBOOK.md) covers backup/key custody, isolated restore, incident response, signing-key rotation and conservative retention/deletion. `ops-artifacts` backups, keys, reports, recovered files and logs are ignored/owner-restricted. No scheduled task, off-device upload, hosted CI execution, external message, payment, deployment, commit or push occurred. **No money was spent.** No unresolved test failure remains. Launch gates stay open: external review, real infrastructure/load/accessibility acceptance, off-device backup/key custody, DB wildcard listener restriction by its administrator, OS parser sandboxing and jurisdiction/hold-aware retention/deletion approval. The local milestone does not certify commercial or regulatory readiness.

## 2026-12-14 — Phase 6 verified local delivery

Implemented `reconciliation/{api,application,domain,persistence}`, narrow ledger/postings application ports, distinct bank read/manage/reconcile permissions, enabled-user tenant authorization, Liquibase changeset 006 (six tables and composite journal-line key), encrypted CSV preservation, preview/commit duplicate review, explicit matching/unmatching, history, exact reports/export, React banking screens, ADR 0005 and repeatable local demo fixtures. See [the phase report](PHASE_6_BANK_RECONCILIATION.md) for modified areas, API contracts, migration, assumptions and limits.

Final verification: **73 backend tests pass on both H2 and isolated MySQL 8.0.44**, including **17 bank integration journeys and three CSV parser tests**. Coverage includes malformed/oversized CSV, source encryption/integrity, exact/possible/conflicting duplicates, stale previews and retries, tenant/role/mapping isolation, disabled identities, posted-line direction/currency/account constraints, partial and multi-item capacities, concurrent imports/confirmations, idempotency, unmatching snapshots, reversal semantics and safe reports. `scripts/verify.ps1 -UseCachedGradle` passed backend tests, frontend lint/TypeScript/production build, **15 local OCR tests** and `pip check`; the final MySQL backend suite also passed. Existing two Python dependency deprecation warnings remain non-failing.

Browser acceptance used synthetic local records only. A reviewed receipt became an independently approved expense and posted **JN-000004** on 2026-12-16, including a 118.00 bank credit on ledger 1000. Created a virtual bank record with last four digits only. Imported two CSV rows, explicitly matched 50.00 of the 118.00 payment (PARTIAL, 68.00 remaining), unmatched with a reason and preserved history, then confirmed the full 118.00 in a new group. The posted bank line is fully consumed; payable and expense lines were absent from eligible evidence. A changed-byte exact duplicate imported zero/skipped one. A different-ID possible duplicate could not commit until its individual acknowledgement, then imported as an unmatched distinct movement. A changed same-ID amount produced CONFLICT and disabled commit. No import created an automatic match or journal.

Final workspace and downloaded CSV agree: three transactions, one reconciled, two unmatched, zero partial; outgoing 241.00, matched 118.00, remaining 123.00. The original downloaded CSV SHA-256 equals the source fixture (`0A77898C9737F8F2B717BAA5296573F6C110497EDF17D8C53485236820549D55`). Both match groups retain confirmation evidence; the old partial group additionally retains its unmatch actor/reason and snapshots. Light/dark and 390px/1440px layouts were inspected, with 375px/1425px document widths excluding scrollbars and contained table/navigation scrolling. Browser warning/error logs were empty. Temporary viewport/theme changes were restored.

Changeset 006 applied to the existing application MySQL schema without deleting prior data. Previous uncommitted work and the original package-lock change were preserved. No unresolved test failures remain. No money was spent; no bank connection, live payment, external message, deployment, commit or push occurred. Canonical CSV/base currency only; provider mappings, feeds, FX, opening/closing-balance certification and production acceptance remain later work.

## 2026-12-14 — Phase 5 verified local delivery

Implemented `postings/{api,application,domain,persistence}`, approved expense/accounting application ports, distinct journal permissions, Liquibase changeset 005 (five tables and composite tax key), journal review/history and pending posting outbox, exact trial balance, safe bounded CSV and the React journal workspace/detail/preparation screens. ADR 0004 records module-cycle avoidance, accountant-only posting, self-posting denial, gross/recoverable tax rules, base-currency limit, retry behavior and reversal/replacement intent. Posted headers/lines remain unchanged. Journal details, trial balances and exports receive privileged-read audit records.

Final verification: **53 backend tests pass on H2 and isolated MySQL 8.0.44**, including **13 journal integration journeys** and the retained 40 earlier tests. Journal tests cover exact generated sides, source snapshots, review/reject/reopen, stale commands, account/tax/period revalidation, unauthorized/foreign access, unapproved sources and client overrides, FX rejection, HALF_EVEN rounding, balanced/unbalanced tampering, full reversals/open-period corrections/replacements, concurrent posting/reversal/period closure, suspended/self-submitting accountants, idempotent posting/outbox, posted trial balance and CSV escaping. Shared expense fixture extraction preserves the existing Phase 4 suite. Frontend lint, TypeScript and Vite production build pass; 15 local OCR tests and `pip check` pass. Existing Python dependency deprecation warnings remain non-failing.

Browser acceptance used synthetic local records only. The owner prepared a journal from approved `EXP-A6B0D317`: debit 5000 cost 100.00, debit 1400 input tax 18.00, credit 2200 payable 118.00. The owner could request review and had zero posting controls. The accountant explicitly reviewed/posted **JN-000001** (2026-12-14), prepared/edited/reviewed/posted its exact full reversal **JN-000002** (2026-12-15), and prepared an explicit generation-2 replacement **JN-000003** (2026-12-16, tax included in expense cost). The original and its original lines stayed visible and unchanged. Original plus reversal gave zero net trial balance. The full three-entry report gave movement totals 354.00/354.00 and net debit/credit totals 118.00/118.00; the inclusive December 15 cutoff showed movement 236.00/236.00 and zero net balance. Downloaded CSV was parsed locally: eight rows, three distinct journals, exact decimal debits/credits 354.00/354.00. Light/dark themes, 390px mobile and 1440px desktop were inspected; document widths were 375px/1425px excluding scrollbars, with contained table/navigation scrolling. Workflow browser warning/error logs were empty.

Migration 005 applied successfully to the existing application MySQL schema without deleting prior data. Resolved during checks: explicit CHAR currency schema mapping; test fixture membership-version reuse; replacement creation requiring explicit latest-original intent even for identical mappings; native date-control commit verification; and success-status theme styling. No money was spent. No real payment, bank transfer, external message, deployment, commit or push was performed. Bank reconciliation and production hardening remain later phases; no commercial readiness or statutory accounting claim is made.

## 2026-12-14 — Phase 4 verified local delivery

Implemented the `expenses` capability, Liquibase changeset 004 (nine tables and reviewed-source composite key), application-only document/ledger/directory ports, shared exact `common.domain.Money`, and the React expense workspace/settings/detail screens. The report and ADR 0003 describe command/version scopes, policies, lifecycle, limits, and deferred work. No original source totals can be overridden by the client; approval/posting/payment remain distinct.

Final verification: **40 backend tests passed on H2 and isolated MySQL 8.0.44**, including 13 expense journeys and both concurrent vote/duplicate-submission tests. `scripts/verify.ps1 -UseCachedGradle` passed frontend lint, TypeScript, production build, **15 Python OCR tests**, and `pip check`. MySQL changeset 004 also applied successfully to the existing development schema without deleting records. The two existing Python dependency deprecation warnings remain non-failing.

Browser acceptance used synthetic local data only: published a two-stage role-based policy; created `EXP-A6B0D317` from the reviewed PDF; allocated exact LKR 100.00 net + 18.00 tax; submitted; requested business context as the independent approver; edited/saved/resubmitted as the owner; approved stage 1 as the approver and stage 2 as the accountant. The final expense is APPROVED, attempt 1 remains CHANGES_REQUESTED, attempt 2 retains both independent votes, and all comments/snapshots/history remain visible. The submitter had no approve controls. A later policy revision changed reminders from 24 to 48 hours while the approved run retained its 24-hour snapshot. Notification read status and source links worked. Mobile 390px and desktop 1440px views and both themes were checked; mobile document width was 375px (scrollbar excluded), with table/navigation scrolling contained. Browser warning/error logs were empty during the completed workflow.

Resolved during verification: exact-amount canonicalization for idempotent create retries (`100` and `100.00`); deterministic due-time boundaries in immediate worker fixtures; aggregate version increments on partial quorum/delegation; composite review FK prerequisites; and expense action colors/widths inherited from sidebar controls. No money was spent. Local seed identities use the in-memory dev mailbox. No real messages, journal postings, payments, commits, pushes, or deployment were performed. Production scaling/recovery/security acceptance remains deferred.

## 2026-12-14 — Phase 3 verified local delivery

Implemented private receipt/invoice uploads, AES-GCM encrypted originals, same-tenant/own-document permissions, upload replay keys, duplicate warnings, durable job/outbox rows, bounded retries and lease recovery, fail-closed safety scanning, local CPU OCR, normalized page/line evidence and scores, immutable extraction versions, and exact human-confirmed document snapshots. The processor is a loopback FastAPI service with signed requests, bounded replay tracking, no DB access, and bundled RapidOCR models. ONNX telemetry is disabled. Application OCR has no paid/cloud inference destination; antivirus follows existing host policy.

Migrations/contracts: append-only changeset `003-document-processing` creates four tenant-owned tables; the new `/api/v1/documents` API is detailed in `PHASE_3_DOCUMENTS_OCR.md`. Originals stay unavailable while quarantined/rejected. Review cannot approve an expense, post a journal, or initiate a payment. Processor output cannot prefill review reasons/duplicate consent, stale leases cannot overwrite new attempts, and user corrections survive later extraction updates.

Verification: full H2 and isolated MySQL backend runs passed 27 tests; frontend lint/TypeScript/production build passed; the final local Python suite passed 15 tests, including actual PNG/JPEG/PDF recognition and scanner-error handling; `pip check` passed. Actual live uploads passed Microsoft Defender and OCR, then reached CLEAN/REVIEW_REQUIRED. Browser tests confirmed PDF/image upload, evidence, safe original download, image preview, correction, duplicate acknowledgement, and saved review. The downloaded PDF matched its source SHA-256. Desktop/mobile and both themes were inspected; the 390px view had no page-wide horizontal overflow. Browser warning/error logs were empty during the workflow.

Resolved during verification: a multipart test-helper type mismatch; OCR joining `TOTAL118.00` (rules version 2 preserves original evidence); and the demo seed's organization-array handling, which previously created same-named demo workspaces. Existing demo workspaces were preserved and distinguished, and repeated seed runs now leave counts stable. Python currently reports two dependency deprecation warnings, not failures; production sandboxing and broader accuracy/malware evaluation remain pending.

Files: see `CHANGES_PHASE_3.md`. Previous uncommitted Phase 2 work and the user's pre-existing package-lock modification were preserved. No destructive migration, public deployment, paid purchase, external email, live payment, commit, or push was performed. Encryption/service keys are in ignored local configuration. Full production readiness and later business modules remain unfinished.

## 2026-12-14 — Phase 2 verified delivery

The later Phase 3 delivery is recorded in `PHASE_3_DOCUMENTS_OCR.md` and `CHANGES_PHASE_3.md`. Current verified totals are 27 backend tests and 15 local OCR tests; the following Phase 2 record is historical.

### Implemented

- Added the accounting module with account create/search/filter/edit/deactivation, inclusive non-overlapping periods with audited close/reopen, tax definitions with active same-tenant asset/liability mappings, and an exact currency-aware BigDecimal primitive.
- Added backend-validated `LEDGER_READ` and `LEDGER_MANAGE`: OWNER/ACCOUNTANT manage; VIEWER reads; administrative membership permissions do not imply ledger authority.
- Added Liquibase changeset 002 for `ledger_accounts`, `accounting_periods`, and `tax_codes`, including tenant-leading indexes, uniqueness, checks, optimistic versions, and a composite tenant/account foreign key. Existing data was preserved.
- Added API DTOs, bounded pagination/fixed sorting, version conflicts, hidden cross-tenant resource lookups, explicit validation errors, and audit events in the mutation transaction. Rates serialize as decimal strings.
- Added tenant configuration locking through an application boundary and READ_COMMITTED ledger writes. Concurrent period creation has one winner; account/tax status invariants share the same lock.
- Added the live setup overview and account/period/tax UI, dialogs, filters, loading/empty/error/success states, pagination, original SVG mark/favicon, light/dark tokens, and responsive navigation/tables. No fake financial metrics were added.
- Fixed existing organization/member lazy-loading failures and read-only invitation-preview locking; aligned test configuration with `open-in-view=false`.
- Shared session refresh rotation across restoration and interceptor retries, including StrictMode initialization. Rechecked full-page browser session restoration.
- Removed default DB credentials and shared JWT signing fallback, required a minimum signing-secret length, made SMTP configurable, and allowed the IPv4 origin only in dev defaults. The ignored local config now uses a generated database user restricted to the development/test schemas and a random signing secret.
- Added Java 21 local start/check scripts and repeatable local-only demo seeding. Ran the seed script twice against existing demo data; both runs succeeded without duplicates.
- Created the requested project analysis/product/architecture/database/business-rule/decision/roadmap documentation, phase report, and brand guidelines. Existing v1 error/page conventions and expanded post-MVP scope are explicitly resolved in ADR 0001.

### Verification evidence

| Check | Result |
| --- | --- |
| `scripts/verify.ps1 -UseCachedGradle` with default H2 | Passed: 13 tests, frontend lint, TypeScript, production build |
| Same command with isolated `LEDGERPILOT_TEST_DB_*` | Passed: 13 tests on MySQL 8.0.44, frontend lint/build; schema `ledgerpilot_test`, never the app data schema |
| Liquibase + Hibernate on local application MySQL | Passed: changesets 001/002 applied; later restarts reported no pending changes; schema validation enabled |
| Ledger isolation and permissions | Passed: foreign account read/update, period mutation, foreign tax-account mapping, role denial, suspension, unauthenticated access |
| Financial setup edge cases | Passed: duplicate codes, escaped account search, stale versions, period boundary overlap/backwards dates, closed/missing periods, decimal rate bounds, account-in-use/inactive mapping, currency precision, rounding, mixed currency, magnitude |
| Concurrency | Passed on H2 and MySQL: simultaneous intersecting period creation returns one 201 and one 409 |
| Browser user journeys | Passed: sign-in/reload restoration, live overview/setup, create/edit/search account, tax mapping, period close/reopen reasons, organization picker, members, settings save |
| Browser responsive/theme review | Passed: light/dark, desktop 1440px and mobile 390px; fixed mobile overflow caused by an absolutely positioned screen-reader table header |
| Browser runtime | Fresh result tab: no console warnings or errors. A development hot-refresh context error occurred during editing and cleared on reload; it did not recur in the clean session. |
| Demo repeatability | `scripts/seed-demo.ps1` passed twice without duplicating starter definitions |
| Repository whitespace | `git diff --check` passed; Git's informational LF/CRLF notices remain on this Windows checkout |

Verification used Java 21 and explicitly selected already installed Gradle 9.2.1 because the original 9.7.1 wrapper distribution was locked. The wrapper pin is unchanged. An overlapping forced rebuild briefly removed classes during one backend startup; that startup was rerun successfully after the test build finished. Run checks and backend startup sequentially, as documented. No test failures remain.

### Contracts, assumptions, and remaining work

See `PHASE_2_LEDGER_FOUNDATION.md` for the new `/api/v1/ledger` contracts and `CHANGES_2026-12-14.md` for the file manifest. Unknown JSON fields are now rejected; the organization-settings client sends the explicit supported DTO. Existing v1 error/page response shapes remain stable.

Account and tax definitions are setup only. They do not create journal entries, legal tax treatment, or balances. Source approval, posting locks/idempotency, reversals, statement generation, private file scanning, OCR, and the rest of Phases 3–7 remain required. The original `package-lock.json` working change was preserved. No commits, pushes, paid purchases, external mail, public deployment, or live payments were performed.

## Feature record

### Phase 1: authentication, authorization, and multi-tenancy — completed

**Business purpose:** gives global users secure identities and isolates each organization's administration before any financial data is introduced.

**Backend implementation**

- Capability modules: `auth`, `identity`, `tenant`, `authorization`, `audit`, and narrowly shared `common` code.
- BCrypt password hashing; hashed, expiring, single-use verification/reset/invitation tokens.
- Short-lived HS256 JWT access tokens with issuer/audience/expiry/algorithm validation; access tokens remain in frontend memory.
- Opaque rotating refresh tokens in configurable `HttpOnly` cookies; only SHA-256 hashes persist. Pessimistic locking coordinates refresh, and previous-token replay revokes the session family.
- Double-submit CSRF protection for cookie-authenticated refresh/logout, explicit credentialed CORS origins, and per-instance rate limits for sensitive public endpoints.
- Global users, shared-schema tenants, membership-scoped roles, active membership/tenant checks on every tenant service operation, and explicit validated tenant switching.
- Organization creation and owner membership are atomic. General role payloads cannot assign `OWNER`; atomic ownership transfer promotes the target and demotes the current owner. Owners cannot be altered through general membership operations.
- Invitation tenant/email/role/expiry/status binding, matching verified identity, token locking, replay rejection, duplicate prevention, and cancellation.
- Paginated members, invitations, and audit events. Audit records contain actor, tenant where relevant, target, action, request ID/IP context, and time—never credentials or raw tokens.
- Versioned REST endpoints under `/api/v1` with validated DTOs and consistent application error bodies.

**Frontend implementation**

- Registration/verification, login, forgot/reset password, organization creation/selection, dashboard, profile/password, organization settings, members/invitations/roles, invitation acceptance, access denied, and expired-session experiences.
- Axios client with access token in memory, credentialed cookies, CSRF header, one coordinated refresh promise, one bounded request retry, and refresh-loop prevention.
- Session restoration after reload, state clearing on logout, selected-tenant token replacement, protected routes, and role-aware administrative navigation.
- Responsive custom styling replacing the Vite starter interface; loading, validation, success, error, and empty states are represented.

**Persistence and migrations**

- Liquibase changeset: `ledgerpilot-backend/src/main/resources/db/changelog/changes/001-phase-one.yaml`.
- Tables: `users`, `tenants`, `memberships`, `invitations`, `refresh_sessions`, `one_time_tokens`, and `audit_events`.
- Foreign keys, tenant-leading indexes, email/slug/token uniqueness, tenant-user membership uniqueness, timestamps, and optimistic versions are present.
- Hibernate remains `ddl-auto=validate`; production schema mutation is migration-only.

**Architecture decisions**

- Shared database/shared schema with mandatory tenant scoping for tenant-owned records. Future repositories must use `(tenant_id, id)` access; browser-provided tenant IDs are not authority.
- Permissions come from the current database membership rather than long-lived JWT role claims, so suspension/removal/role changes affect subsequent tenant operations immediately.
- Fixed roles are sufficient for Phase 1 and prevent premature custom-policy complexity. The role matrix and future accounting responsibilities are in `docs/PHASE_1_AUTH_TENANCY.md`.
- A development-only in-memory mailbox exposes test tokens without production logging. Production uses Spring mail configuration.
- H2 MySQL mode provides local constraint/transaction integration coverage; real MySQL/Testcontainers remains a CI hardening step.

**Configuration requirements**

| Variable | Purpose | Local default/example |
| --- | --- | --- |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/ledgerpilot` |
| `DB_USERNAME`, `DB_PASSWORD` | Database credentials | Required external configuration; no default username/password |
| `FRONTEND_ORIGIN` | Exact credentialed CORS origin | `http://localhost:5173` |
| `FRONTEND_BASE_URL` | Email-link web origin | `http://localhost:5173` |
| `AUTH_JWT_SECRET` | HMAC signing secret, minimum 32 random bytes | Required in every environment; no shared signing fallback |
| `AUTH_JWT_ISSUER`, `AUTH_JWT_AUDIENCE` | JWT trust boundaries | `ledgerpilot`, `ledgerpilot-web` |
| `ACCESS_TOKEN_MINUTES`, `REFRESH_TOKEN_DAYS` | Session lifetimes | `10`, `30` |
| `AUTH_COOKIE_SECURE`, `AUTH_COOKIE_SAME_SITE` | Refresh/CSRF cookie policy | `false`, `Lax` locally; review for deployment topology |
| `MAIL_FROM`, `SPRING_MAIL_*` | Production mail transport | No production credentials checked in |
| `VITE_API_URL` | Frontend API base | `/api/v1` through the local proxy |

Examples live in each application's `.env.example`. Use `SPRING_PROFILES_ACTIVE=dev` for the in-memory mailbox.

**Known limitations / external requirements**

- Production requires MySQL, HTTPS, strong external JWT secret, explicit deployed frontend origin, secure cookie settings, and working SMTP configuration.
- The rate limiter and dev mailbox are process-local; use shared infrastructure for multi-instance production rate limiting and a durable mail/outbox strategy.
- Integration tests support H2 and isolated MySQL through `LEDGERPILOT_TEST_DB_*`; local MySQL 8 verification was added on 2026-12-14.
- Frontend does not yet expose audit-event browsing or an ownership-transfer button; both backend APIs are implemented and documented.
- No accounting, document, subscription, OCR, AI, PayHere, platform super-admin, or tenant-impersonation behavior exists.

## Verification record

| Date | Check | Result |
| --- | --- | --- |
| 2026-10-10 | `gradlew.bat test` with Java 21 | Passed: 4 tests covering Spring context, Liquibase/Hibernate validation, browser CORS preflight, registration/verification/login, refresh rotation and family revocation, password-reset expiry/single-use, organization selection, invitation acceptance/replay, role escalation denial, final-owner protection, membership suspension, and permission enforcement. |
| 2026-10-10 | `npm.cmd run lint` | Passed with no reported warnings or errors. |
| 2026-10-10 | `npm.cmd run build` | Passed: TypeScript and Vite production build, 83 modules transformed. |
| 2026-10-10 | Browser/API connectivity regression | Passed: configured-origin preflight returns origin and credentials headers; Vite `/api` proxy reaches backend validation endpoint. |

## Change log

### 2026-10-10 — Phase 1 completed

- Added the Phase 1 Liquibase schema and modular backend implementation.
- Added secure browser session/token handling, identity recovery, tenant selection, fixed authorization, organization/membership/invitation workflows, ownership safeguards, and audit events.
- Replaced the Vite starter with the Phase 1 responsive application and protected API client.
- Added API/architecture/security/permission documentation, environment examples, local email testing instructions, and integration coverage.
- Corrected explicit CORS source wiring, added a browser-preflight regression test, and routed local frontend API calls through the Vite same-origin proxy. Development health now ignores SMTP because the dev mailbox replaces SMTP delivery.

### 2026-10-10 — Project record initialized

- Audited and documented the original backend/frontend foundations.

### 2026-12-15 — Personal financial dashboards and saved reports

Added migration014 and scoped presentation definitions with version conflicts/audit; real activity data uses the existing exact trial balance under one repeatable-read snapshot. Added the widget/date/chart editor, named report save/open/update, personal default dashboard, unsaved-change protection and full report CSV. 129 backend tests and eight frontend tests pass; build/lint clean. Local MySQL migration and desktop/mobile save/reload/export checks passed. No financial data was rewritten; no paid service/deployment. [Files, contracts, commands, evidence and remaining scope](CUSTOM_DASHBOARDS_SAVED_REPORTS.md).

### 2026-12-15 — Local notification templates and automation

Added migration015, typed versioned templates and bounded rules over six expense events, preview/history APIs, captured delivered-message provenance and atomic dispatch deduplication. Tightened private inbox visibility after role changes and serialized reminder candidates in tenant-first order without changing policy limits. Added shared-design-system editor/history/mobile UI. Final 136 H2 backend tests, eight frontend tests, build/lint and populated MySQL/browser acceptance pass; the intermediate stale test fixture was corrected. New synthetic expense EXP-AFAD2D98 is cancelled, default assignment template restored as revision2, posted totals remain708.00/708.00. No money or deployment. [Changed files, contracts, verification and limits](LOCAL_NOTIFICATION_AUTOMATION.md).

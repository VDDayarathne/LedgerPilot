# LedgerPilot backend

Spring Boot 4.1.1 / Java 21 modular-monolith API for LedgerPilot.

## Run locally

Create a MySQL database named `ledgerpilot`, copy `.env.example` to the Git-ignored `.env`, fill in its local values, and start the backend. The backend loads `.env` automatically when it is started from this directory.

Use the development profile for the in-memory test mailbox (Gmail is not used in this profile):

```powershell
$env:SPRING_PROFILES_ACTIVE='dev'
.\gradlew.bat bootRun
```

The API is available at `http://localhost:8080/api/v1`. Development email can be inspected at `GET /api/v1/dev/mailbox?email=user@example.com`; this endpoint does not exist outside `dev` and `test` profiles.

Run tests with a Java 21 JDK:

```powershell
.\gradlew.bat test
```

See `../docs/PHASE_1_AUTH_TENANCY.md` for architecture, permissions, tenant-isolation rules, API routes, and production configuration.

Phase 2 adds tenant-scoped account/period/tax APIs, Liquibase changeset 002, decimal money primitives, and concurrency/authorization tests. See `../docs/PHASE_2_LEDGER_FOUNDATION.md`. Database credentials and a JWT secret of at least 32 bytes are now required, with no checked-in fallback password or signing key. `SPRING_MAIL_HOST` and `SPRING_MAIL_PORT` are configurable; dev/test uses the in-memory mailbox.

Phase 4 adds reviewed-source expenses and configurable approvals through the `expenses` capability and changeset 004. See [the Phase 4 report](../docs/PHASE_4_EXPENSES_APPROVALS.md) for endpoints, roles, lifecycle, policy conditions, snapshots, and tests. Scheduled reminders are in-app only; `app.expenses.reminders-enabled=false` disables automatic polling (default enabled), and `app.expenses.reminder-poll-ms` defaults to 60000. The exact shared Money primitive is in `common.domain`. Approval creates no financial posting/payment.

Phase 5 adds the `postings` capability and changeset 005: approved-source balanced journals, explicit accountant review/posting, immutable numbered entries, full reversals and explicit replacement generations, a durable pending outbox, trial balance and safe CSV export. Only ACCOUNTANT has `JOURNAL_POST`; expense submitters cannot post their own source. This release rejects foreign currency rather than inferring FX. See [Phase 5](../docs/PHASE_5_JOURNALS_POSTING.md). No payment/bank transfer or external delivery occurs.

Phase 6 adds `reconciliation` and changeset 006: bank records, encrypted canonical CSV previews/commits, reviewed duplicates, explicit partial/multi-item allocations against posted bank lines, unmatching/history and safe movement reports. OWNER/ACCOUNTANT manage imports; only ACCOUNTANT confirms/unmatches. `BANK_IMPORT_STORAGE_KEY` optionally supplies a separate 32-byte base64 AES key; otherwise the existing document storage key is used. Preserve keys with the data. Canonical header: `transactionId,date,description,reference,amount,currency`; UTF-8, 1 MiB/1,000 records, base currency, signed exact decimals. See [Phase 6](../docs/PHASE_6_BANK_RECONCILIATION.md) for full contracts and limits. No bank connection or funds transfer occurs.

From the repository root, `scripts/start-backend.ps1` selects Java 21. Pass `-UseCachedGradle` on this machine to use verified cached Gradle 9.2.1 while the pinned 9.7.1 distribution is locked. `scripts/verify.ps1` runs all backend/frontend checks. MySQL integration tests use a dedicated `ledgerpilot_test` schema and the `LEDGERPILOT_TEST_DB_*` variables in `../docs/testing/README.md`.

Phase 7 adds TOTP/recovery, current-session JWT validation, privileged MFA in `prod`, safe correlation/metrics and configuration guards, loopback binds and graceful shutdown. Append-only migrations 007/008 add identity MFA/session state with MySQL boolean alignment. Optional `MFA_STORAGE_KEY` defaults to the document key locally; preserve encryption keys with recovery data. The `prod` profile requires a private PKCS12 TLS keystore, secure cookies, reviewed HTTPS origins/secrets/mail and no dev/test profile. This configuration does not deploy anything. See [Phase 7](../docs/PHASE_7_LOCAL_READINESS.md) and [backup/recovery runbook](../docs/operations/LOCAL_RUNBOOK.md). Jackson/Tomcat security versions are explicitly overridden; `dependencyInventory` exports public runtime package versions for the local advisory check.

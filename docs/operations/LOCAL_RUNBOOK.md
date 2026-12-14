# Local operations, backup and disaster recovery

Scope: single Windows developer workstation, PowerShell 7, Java 21, installed MySQL 8 tools and the existing Python environment. No paid service, cloud destination, scheduled job, deployment or container is activated. Read ADR 0006 and the Phase 7 report before interpreting these checks as launch acceptance.

## Recovery objectives and monitoring

Local targets: zero errors in the smoke sample; backend readiness p95 under 1,000 ms; backend and OCR health UP; complete a small-fixture restore within 15 minutes. These are development acceptance thresholds, not measured production availability or load capacity. A proposed launch RPO is 24 hours with daily encrypted backups and RTO 4 hours; an operator must approve these and establish an independent off-device copy before launch. There is no standing monitor/scheduler in this release.

`scripts/monitor-local.ps1 -Samples 20 -IntervalSeconds 1` samples readiness and OCR and writes an ignored JSON report. Non-ready services or slow readiness fail the command. API metrics use fixed status-class labels, never document text, query strings, IDs or account data. Public health reveals status only; actuator internals are not exposed. Readiness includes DB; production also includes SMTP, while dev/test uses the in-memory mailbox. Graceful shutdown has a 30-second ceiling. Stop traffic first; never restart during forced compilation into the running class directory.

## Consistent encrypted backup

1. Stop all application writers, document workers, reminders and schema migration activity. The scripts reject a listening backend on the expected port, but cannot detect arbitrary other tools writing the database. Keep MySQL running. Never copy only SQL while document writes are active.
2. From the repository root run `./scripts/backup-local.ps1`. It uses the ignored backend `.env`, default installed MySQL bin path and document storage directory. Alternate values are explicit script parameters. `mysqldump` uses InnoDB single-transaction mode without database-routing commands. No password appears in command arguments and no plaintext dump file is created. A child-only credential environment still requires trusted same-user processes.
3. The command verifies an AES-256-GCM archive and its entry hashes. Ignored `ops-artifacts/backups/*.lpbackup` contains SQL, encrypted document files, a manifest and required application recovery secrets. Database credentials are not included. Bank CSV ciphertext is already in SQL. The backup includes all users/tenants and is sensitive even while encrypted.
4. The separately generated `ops-artifacts/keys/backup.key` is owner-only and never inside the archive. Both backup and key directories are restricted to the current OS identity. Preserve a separate secure copy of this key; losing it makes backups unrecoverable. Copies on the same disk do not protect against workstation loss. No external copy is performed by these tools.
5. Inspect the returned success/hash and preserve independent copies before any migration. Source-size preflight is limited to 256 MiB, SQL reader to 128 MiB characters and the encrypted envelope to 512 MiB; larger production data requires a reviewed streaming backup solution. These are input ceilings, not a promise of 512 MiB peak RAM. Never silently truncate.

No automatic purge is configured. Suggested launch policy: daily encrypted backups for 30 days, monthly copies for 12 months, subject to holds/jurisdiction and approved storage budget. Review old artifacts manually; never delete the only verified restore point or its key. A backup under active legal hold must not expire.

## Isolated restore drill

Use an existing isolated schema to which the local DB user has access; the default is **ledgerpilot_test**, which is disposable test data. Stop the backend on 8080 and any recovery clone on 8081 first. Do not run integration tests against the schema concurrently.

```powershell
$backup = Get-ChildItem ./ops-artifacts/backups/*.lpbackup |
  Sort-Object LastWriteTime -Descending | Select-Object -First 1
./scripts/restore-drill.ps1 -BackupPath $backup.FullName -DisposableTarget
```

The script refuses the application database and targets outside `ledgerpilot_test` or `ledgerpilot_recovery_*`. The explicit switch acknowledges that the named test schema is disposable. Before resetting its tables it saves its prior SQL in an encrypted envelope in the private recovery directory. Target-only table reset removes stale tables from later versions before restoring an older snapshot. This prior-state file contains SQL directly after `Unprotect-Bundle`, unlike the full ZIP backup; use only for supervised test-schema recovery. The schema must already exist; no new admin credentials or database privilege grants are created. Restore only backups generated and authenticated under your trusted key custody; this is not a sandbox for arbitrary SQL supplied by another party.

All archive authentication, path allowlisting and entry hash validation complete before target mutation. Round-trip dumps verify schema and row content; only redundant MySQL column CHARACTER SET text implied by COLLATE is normalized. Every recovered file hash is checked. Restored sessions are revoked so backup tokens cannot regain access. The report and private recovered keys live under a fresh ignored, owner-only recovery directory. Financial rows, approvals, postings and reconciliation history are retained.

Start the clone with the returned recoveryRoot:

```powershell
./scripts/start-recovery.ps1 -RecoveryRoot '<returned recoveryRoot>' -UseCachedGradle
```

It binds 127.0.0.1:8081, overrides the target DB and document directory, disables processing/reminders and uses only the dev mailbox. `verify-recovery.ps1 -RecoveryRoot '<returned recoveryRoot>'` verifies the accepted synthetic demo's login, decrypted PDF/CSV hashes, reviewed documents, approved expenses, posted journals, reconciliation history and exact report totals. It uses only existing public synthetic demo credentials, never real accounts. Read APIs may append access-audit records; the original application schema remains untouched. Stop the clone before integration tests. Do not run ordinary seeding against it. An older snapshot can be rehearsed with the current application's append-only migrations; retain the unmodified backup for rollback to the corresponding application version.

## Incident and secret rotation drills

- Availability: run monitoring while services are stopped; confirm a failing exit/NOT_READY alert. Restart owned services and confirm UP. Do not weaken scanner/auth checks to make readiness green.
- Stolen session: logout-all or password reset revokes the server session; old access tokens must immediately receive 401. MFA enable/disable also revokes all sessions. Verify this in the security tests.
- Lost authenticator: password plus one unused recovery code signs in once. Store codes privately when first shown; only hashes persist. Password-reset email alone cannot bypass MFA. No-factor/no-code recovery requires a separately approved identity-verification process; there is no support bypass endpoint.
- JWT compromise: stop writers, preserve evidence, replace AUTH_JWT_SECRET with an independent secret, revoke sessions in the controlled maintenance context, restart and test sign-in. Do not rotate data-encryption keys by simply replacing values; existing ciphertext would become unreadable. Restore a clone with preserved keys and rehearse a reviewed re-encryption migration first. The local wrong-key test must fail closed.
- Data corruption: stop writes, preserve a new incident snapshot, authenticate a known-good backup, restore to an isolated clone, compare content and review audit evidence. Never overwrite the original automatically or delete evidence during diagnosis.

Record incident times, service status, backup IDs/hashes, actor and recovery result, without credentials or source payloads. Real breach notification, external escalation and production failover are deferred operational decisions, not actions taken by this runbook.

For the isolated signing-key drill, keep the ordinary backend stopped and run `test-key-rotation.ps1 -RecoveryRoot '<returned recoveryRoot>'`. It obtains a synthetic session, verifies the clone listener, restarts only that Java clone with a random in-memory signing key, rejects the old token and reruns financial recovery checks. It never prints or writes that token/key. Startup logs and the result are private local artifacts. The new clone remains on 8081; stop it after testing and restart the ordinary backend. Data-encryption keys are preserved. This does not perform a production secret rotation.

## Retention and deletion boundary

Financial sources, approvals, posted journals, bank imports, matches and audit trails are held by default; no unreviewed cascade deletion or scheduled financial purge exists. Account/session revocation restricts access without erasing evidence. Before launch, a data owner must define record-class periods, jurisdiction, data subject handling, legal holds, permitted anonymization, backup expiry and key destruction. A deletion request must first identify protected financial/audit dependencies, export required evidence, approve lawful disposition, apply it through a tested forward workflow and record an audit event. Local readiness does not certify these legal decisions. No production deletion endpoint is activated.

## Repeatable release gate

The local blocker follow-up adds a separate `scripts/launch-check.ps1 -UseCachedGradle` entry point for application plus live MySQL network checks. It currently fails until the installed service's wildcard classic/X listeners are restricted by an administrator. `-SkipBuild` is only a network probe and reports buildChecked=false. The reviewed apply procedure is in [MySQL network hardening](MYSQL_NETWORK_HARDENING.md). The ordinary `release-check.ps1` now includes 15 network transformation/listener safety tests, but those tests do not change or certify the live service. See [the blocker register](../LOCAL_LAUNCH_BLOCKERS.md).

`./scripts/release-check.ps1 -UseCachedGradle` runs configured-secret checks, backup safety tests, backend/frontend/OCR checks and current free npm/OSV advisory lookups. `-Offline` explicitly skips live advisory checks and is not a security release pass. Package inventories/reports are private ignored artifacts. Tests use synthetic records only. The script is the local CI gate; remote CI/CD and deployment execution remain deferred to avoid activating hosted compute/spending.

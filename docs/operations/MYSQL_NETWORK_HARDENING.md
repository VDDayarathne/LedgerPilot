# MySQL network restriction — reviewed administrator action

2026-12-14: **not applied; Windows administrator token required**. The live MySQL80 service uses `C:\ProgramData\MySQL\MySQL Server 8.0\my.ini`. Both classic port 3308 and X Protocol port 33060 currently bind `*` and appear as wildcard `::` listeners. The application SQL identity is restricted to localhost and its two schemas, but that does not restrict the server listeners. Do not mark this blocker resolved based on JDBC using localhost.

This agent session has a medium-integrity token with Administrators membership marked deny-only. Opening the installed option file for writing was denied. The apply script independently rejected the current token before attempting service/configuration changes. No elevation, privilege workaround, firewall weakening or alternate database copy was attempted. The installed file's before/after hash is unchanged.

## Reviewable fix and evidence

Launcher follow-up: the `.cmd` now enters a Windows PowerShell 5.1-compatible bootstrap before locating PowerShell 7.4+. It can use the checkout's ignored `scripts/powershell-runtime.local` record (absolute path plus SHA-256), so an elevated account's different USERPROFILE does not hide the existing runtime. The executable name, Microsoft Authenticode signature, recorded hash where supplied, and minimum version are checked. No runtime is downloaded, no execution policy is disabled and no UAC is invoked automatically. The bootstrap imports the native Windows security module explicitly instead of relying on a possibly inherited PowerShell 7 module search path.

Every real launch writes non-secret stages to `scripts/harden-mysql-last-run.log`, even if runtime discovery fails. It records Windows administrator status, runtime version, whether private configuration is readable, entry into the hardening script and its exit code. No password, key or SQL payload is logged. Four tests pass for the native 5.1 bootstrap, alternate profile, missing runtime and hash mismatch; tests use separate private logs and never apply the service change. A diagnostic-only run is `harden-mysql-local.cmd --diagnose --no-pause`; it does not apply anything, including when run as Administrator. A zero diagnostic exit is not a successful hardening result.

`scripts/harden-mysql-local.ps1` defaults to review-only. It derives a candidate from the existing option file, preserves unrelated sections/options, replaces both server bindings with `127.0.0.1`, restricts any existing administrative binding without enabling a new one, and rejects included files/ambiguous server sections. The installed `mysqld.exe --validate-config` accepted the candidate. `test-mysql-network.ps1` passes 15 transformation/listener safety checks. No installed setting changes in review mode.

On apply it requires an administrator token, verifies the service uses the named option file, requires an authenticated application backup and stopped backend/clone, records a private original option-file copy, stops/restarts only MySQL80, and checks every TCP listener owned by that server process plus both SQL binding variables. If a change has begun and verification fails, it restores the previous option file and attempts to restart the original service. A rollback may restore the prior exposed binding; always inspect the returned failure and live listener report. Included/persisted or other settings that override this candidate cannot be silently accepted: live verification fails. The original configuration is retained for supervised recovery.

## Apply using an elevated PowerShell 7 window

Logging into MySQL as `root` is not Windows elevation. Follow-up live checks still showed both wildcard listeners after the user clarified that the MySQL account had been used. In File Explorer, right-click `D:\New folder\LedgerPilot\scripts\harden-mysql-local.cmd` and select **Run as administrator**. The launcher selects the bundled PowerShell runtime when available, requires PowerShell 7.4+ for the cryptography tools, preserves the script exit code and keeps its result visible. It does not trigger elevation itself. Windows PowerShell 5.1 now fails early with a clear message rather than a later cryptography error. `--no-pause` is reserved for noninteractive launcher tests.

Use **the same Windows account**, elevated with Run as administrator, so its private backup/key ACLs remain available. This is required by Windows, not a routine application approval. The script does not invoke UAC or start an elevated application server.

```powershell
Set-Location -LiteralPath 'D:\New folder\LedgerPilot'
.\scripts\harden-mysql-local.ps1 -Apply -StopLedgerPilot
```

`-StopLedgerPilot` verifies that the sole listener on port 8080 is this checkout's Java backend, refuses unrelated processes or an active 8081 clone, stops that backend and makes a fresh verified encrypted backup before changing MySQL. It does not terminate arbitrary Java programs. A plain `-Apply` instead accepts an explicit `-BackupPath` and requires you to have stopped writers. All other database writers/DDL must also be quiesced; no script can establish that arbitrary tools on the machine are inactive. Restarting MySQL interrupts any other clients of that service; the binding restriction intentionally prevents remote clients.

After a successful apply, return to an **ordinary, non-administrator** PowerShell window:

```powershell
Set-Location -LiteralPath 'D:\New folder\LedgerPilot'
.\scripts\check-mysql-network.ps1
.\scripts\start-backend.ps1 -UseCachedGradle
```

Keep the server running in that ordinary window. In another ordinary window, run the local launch/release check while respecting the existing rule that forced Gradle compilation and a running backend must not share the class-output directory. Stop the backend before `launch-check.ps1 -UseCachedGradle`, then start it afterward. `launch-check.ps1 -SkipBuild` only checks the network gate; its report explicitly says buildChecked=false.

Passing evidence must show SQL `bind_address=127.0.0.1`, `mysqlx_bind_address=127.0.0.1`, successful loopback SQL access and no wildcard/LAN listeners belonging to MySQL, including unexpected additional ports. A firewall rule alone or successful localhost login is insufficient evidence of binding restriction. Confirm normal application readiness and financial reads after restarting. The current automatic network check intentionally exits with failure until these conditions hold.

Reports/configuration candidates/backups are ignored private files under `ops-artifacts`. No credential is printed or included in process arguments. No schema migration, financial mutation, paid service or deployment is part of this fix.

References: MySQL's [classic binding variable](https://dev.mysql.com/doc/refman/8.0/en/server-system-variables.html#sysvar_bind_address) and [X Protocol binding](https://dev.mysql.com/doc/refman/8.0/en/x-plugin-options-system-variables.html) are startup settings; restricting both avoids leaving a second protocol exposed.

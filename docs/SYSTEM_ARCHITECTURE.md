# System architecture

The canonical architecture is [architecture/ARCHITECTURE.md](architecture/ARCHITECTURE.md). Existing identity behavior is described in [PHASE_1_AUTH_TENANCY.md](PHASE_1_AUTH_TENANCY.md).

## Implemented flow

```text
React + TypeScript + Vite
  -> same-origin /api proxy during development
  -> Spring Security (JWT + membership permissions)
  -> module application service + transaction
  -> module JPA repository
  -> MySQL (Liquibase-owned schema)
```

The accounting module owns ledger accounts, periods, tax codes, money validation, and its DTOs. It asks the authorization service for an immutable context and the tenant application service for a tenant configuration lock. It does not access another module's repository or tenant entities. Audit writes participate in the same transaction.

Writes use READ_COMMITTED plus a tenant row lock. This serializes configuration changes and avoids the stale snapshot possible when checking period overlap after waiting for a lock under MySQL REPEATABLE_READ. Mutable records also carry optimistic versions submitted by the UI.

The browser stores access tokens in memory; session restoration and unauthorized-request retries share one refresh promise. Theme preference is the only new persisted browser preference. The database remains authoritative for authorization.

## Local document processing and future boundaries

Phase 3 adds AES-GCM encrypted originals, local quarantining/scanning, durable database jobs, lease-fenced scheduling, immutable extraction results, and human review. Spring sends HMAC-authenticated bounded bytes to a loopback-only FastAPI service. Microsoft Defender/ClamAV scans before a short-lived parser/OCR child validates images/PDFs and runs bundled RapidOCR CPU models. Python receives no database or JWT credential. Untrusted output is structurally checked before persistence; OCR cannot prefill review reasons or duplicate acknowledgements.

The job row is the initial transactional outbox. Claim/finalize transactions are short; processing occurs outside them. Lease tokens prevent late/duplicate attempts from overwriting accepted results, and actor membership is revalidated. Reviewed documents remain separate from future expense/posting workflows. See ADR 0002 and the Phase 3 report.

Redis, RabbitMQ, S3, and containers are not prerequisites for the local application. Production OS sandboxing, TLS if the processor moves off-host, key management, retention, recovery, and broader security/accuracy evaluation remain deployment gates.

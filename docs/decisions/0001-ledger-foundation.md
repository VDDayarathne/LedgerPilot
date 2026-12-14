# ADR 0001: Tenant-safe ledger setup on the existing stack

Status: Accepted. Date: 2026-12-14.

## Context

Phase 1 supplies users and tenant administration. Financial modules are absent. The approved roadmap places chart-of-accounts, periods, tax/account mappings, and deterministic money before document/expense/posting workflows. The master prompt suggests Next.js but also requires preserving existing technology; the established client uses Vite. The existing v1 API uses Spring page responses and a structured `message` error body rather than the future conventions document's cursor/problem shape.

## Decision

Keep React/Vite, Java 21, Spring Boot, JPA, MySQL, and Liquibase. Add a cohesive accounting module with tenant-scoped setup endpoints and DTOs. Accounts have immutable code/type; tax definitions and period date ranges are immutable. Status/name changes require optimistic versions and audit writes. Use a tenant application-service lock to serialize setup writes, with READ_COMMITTED on the owning accounting transaction. This prevents overlap and account/tax activation races without introducing a broker or distributed lock.

OWNER and ACCOUNTANT manage setup; VIEWER reads it. ADMIN retains administrative permissions without ledger access. This defines setup authority only; future posting/payment authority must remain distinct.

Continue the implemented v1 error and Spring `Page` response contract, with a fixed allow-listed sort and page sizes 1–200 on ledger endpoints. The API conventions' RFC 9457 and cursor examples remain target architecture rather than silently breaking Phase 1. Reject unknown JSON request fields so financial commands cannot smuggle unsupported fields. Update the existing organization settings client to send only its supported DTO fields.

## Alternatives

An in-memory mutex does not protect multiple processes. A period unique-start constraint cannot prevent intersecting ranges with different starts. A lock with default MySQL REPEATABLE_READ can still observe a prior snapshot after waiting. Distributed infrastructure adds cost and operational work without a current throughput need. Replacing the frontend delays the account setup workflow and duplicates working identity behavior.

## Consequences and security

Configuration writes for one tenant are serialized. This favors correctness over maximum setup throughput; future high-volume posting needs its own locking and sequence design. Composite tax/account keys protect tenant consistency in addition to application validation. No journal postings, payments, or official tax rates are inferred. No paid service is introduced.

## Migration and rollback

Append-only changeset 002 adds three new tables without modifying existing records. A rollback must first preserve any ledger setup data and respect foreign keys; no automated destructive rollback is supplied. Correct forward with a new changeset. The UI can hide the ledger route while leaving the schema and history intact.

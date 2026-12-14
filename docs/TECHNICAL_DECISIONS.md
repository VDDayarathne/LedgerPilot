# Technical decisions

Durable decisions are recorded in [decisions/0001-ledger-foundation.md](decisions/0001-ledger-foundation.md).

Phase 3 decisions are in [ADR 0002](decisions/0002-local-document-processing.md): separate loopback FastAPI, bundled CPU OCR, encrypted originals, the existing local scanner, durable lease-fenced jobs, and explicit human review. No paid endpoint, broker, or container is introduced. Backend structural validation and UI prefill allow-lists treat extraction as untrusted.

- Preserve React/Vite and the Spring modular monolith; migrating to Next.js would not resolve the current missing accounting workflows.
- Implement accounts/periods/tax mappings before expenses and posting, following the approved roadmap.
- Use BigDecimal and explicit currency precision; serialize rates and future money as strings.
- Scope every new financial resource by tenant and add composite tenant/account foreign keys.
- Serialize configuration writes per tenant with database locks and READ_COMMITTED; retain optimistic versions for stale browser edits.
- Preserve the implemented v1 error and page shape for compatibility. RFC 9457 and cursor pagination remain a separately planned contract migration.
- Reject unknown request fields; the organization settings client now sends its command DTO explicitly.
- Keep the original Gradle wrapper pin. Provide an explicit installed-Gradle fallback for this machine's distribution-lock problem.
- Use an original code-native SVG identity and CSS theme tokens; no purchased asset, image generation, font service, or paid design tool is required.

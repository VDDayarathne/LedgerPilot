# ADR 0008 — Focused configuration and relational master catalogs

Status: Accepted for the local incremental implementation, 2026-12-15.

Keep financial records, accounts, taxes, periods, expenses and workflows in their existing modules. A new masterdata capability owns a bounded catalog of business reference records with typed columns (kind, code, name, description, branch link, payment days, effective dates and active state). It is not a universal entity/JSON engine. Immutable system document-type defaults are application-owned reference definitions; tenant document-type rows can override their names/state explicitly. There is no tenant UI for platform administration.

Writes require MASTER_MANAGE, held by OWNER/ADMIN; tenant readers require MASTER_READ. Accountant and viewer can inspect catalogs but do not gain administrative writes. Existing financial permissions are unchanged. Writes serialize under the existing tenant lock and require expected row versions, preserving transaction and uniqueness semantics. No destructive delete API is provided. Same-tenant foreign keys and validation protect branch relationships; active children prevent parent deactivation. History snapshots and audit entries are transactional. Future consuming financial modules must use application ports and preserve historical references/snapshots.

This phase adds no script-based rule execution, arbitrary SQL, infrastructure, external service, paid dependency or deployment. Later dynamic behavior must use registered schemas and controlled evaluation, with separate ADRs if module boundaries change.

## Versioned presentation configuration follow-up

Configuration revisions are a separate relational module with a registered key allowlist, explicit allowed scopes and immutable values. The first real consumer is master-data page size. Organization defaults may be overridden only by the current user's presentation preference. Branch and financial-policy keys require dedicated consumers and historical snapshots before registration. Arbitrary client-provided configuration keys, scripts and financial/security bypasses are rejected. Publication/deactivation use tenant serialization, optimistic versions and transactional audit. Restoration copies a value into a new revision; deactivation/expiry never resurrects a superseded override.

# API Conventions

## Basics

Phase 7 adds `/api/v1/auth/mfa` status and password-proven enroll/enable/disable commands, optional `secondFactor` on login/password-reset/password-change (required for enabled MFA), immediate server-session revocation checks, safe correlation response headers and status-only liveness/readiness routes. Existing financial DTO/page/error contracts remain unchanged. See [Phase 7](../PHASE_7_LOCAL_READINESS.md) for errors, limits and migration.

**Implemented v1 compatibility:** Phase 1 and Phase 2 currently return Spring Page collections and the structured `message` error body documented in their phase reports. The cursor and RFC 9457 formats below describe a future coordinated contract migration, not a format these endpoints already return. ADR 0001 records this resolution. New ledger endpoints cap page sizes at 200, use fixed sorting, and reject unknown request fields.

- Public endpoints use JSON over HTTPS under `/api/v1`.
- Resource names are plural nouns; paths do not contain verbs unless representing an action that is not CRUD, such as `POST /expenses/{id}/submit`.
- JSON properties use `camelCase`; timestamps use RFC 3339 UTC; dates use ISO `YYYY-MM-DD`; currencies use ISO 4217 codes.
- Money is serialized as a decimal string to preserve precision, for example `"123.45"`.
- DTOs define contracts. Persistence entities are never request or response bodies.
- OpenAPI is the authoritative machine-readable contract once endpoints exist.

## Tenant context and authorization

The implemented API selects an active tenant through `/api/v1/organizations/{id}/select`, then resolves tenant context from the validated access token and current database membership. Existing tenant endpoints remain stable. Future APIs may use explicit tenant paths only through a documented, versioned contract change. A client-supplied tenant identifier is never proof of access.

Use `404 Not Found` when exposing resource existence would leak another tenant's data. Use `403 Forbidden` for known resources where revealing existence is safe.

## Requests and validation

Local hardening follow-up: JSON request bodies are capped before deserialization, including chunked requests and `application/*+json`. Default is 262,144 bytes; `MAX_JSON_BYTES` can configure 1,024–1,048,576 bytes. The request boundary returns HTTP 413 with code `JSON_BODY_LIMIT` and a safe message. Existing multipart/file limits and financial DTO contracts remain separate and unchanged. Tomcat connection timeout is explicitly 10 seconds for the local baseline; target-infrastructure tuning remains required.

- Reject unknown fields for security-sensitive and financial commands unless compatibility requires otherwise.
- Apply syntactic DTO validation at the boundary and domain validation in application/domain services.
- Trim and normalize identifiers deliberately; do not silently modify financial descriptions or evidence.
- Mutating endpoints that may be retried accept `Idempotency-Key`; scope stored keys to organization, actor, endpoint, and request hash.
- Optimistic updates use a version field or `If-Match`; stale changes return `409 Conflict`.

## Responses

- `200 OK`: successful read/action with a body.
- `201 Created`: resource created, with `Location`.
- `202 Accepted`: asynchronous job accepted, with job/status resource.
- `204 No Content`: successful mutation without a response body.
- `400`: malformed input; `401`: unauthenticated; `403`: forbidden; `404`: absent/concealed; `409`: state or idempotency conflict; `422`: well-formed request violating domain validation; `429`: rate limited.

Single-resource responses use the resource directly. Collections use:

```json
{
  "items": [],
  "page": { "nextCursor": null, "limit": 50 }
}
```

Prefer stable cursor pagination ordered by `(createdAt, id)`. Default limit is 50 and maximum 200. Filters are explicit query parameters; sort fields are allow-listed.

## Errors

Use `application/problem+json` based on RFC 9457:

```json
{
  "type": "https://api.ledgerpilot.example/problems/validation-error",
  "title": "Validation failed",
  "status": 422,
  "code": "EXPENSE_TOTAL_MISMATCH",
  "detail": "The total does not equal subtotal plus tax.",
  "instance": "/api/v1/organizations/.../expenses/...",
  "correlationId": "...",
  "errors": [{ "field": "total", "code": "mismatch" }]
}
```

Error codes are stable and documented. Details must not expose stack traces, SQL, secrets, cross-tenant identifiers, or provider payloads.

## Compatibility and operations

Phase 6 bank setup/import/preview/commit/source, posted bank-line suggestions, explicit reconciliation/unmatch/history and safe CSV/report routes are detailed in [PHASE_6_BANK_RECONCILIATION.md](../PHASE_6_BANK_RECONCILIATION.md). Preview uses natural tenant/bank/file hash replay; commit requires exact preview/import/bank versions and duplicate acknowledgements. Matching requires an actor-scoped Idempotency-Key and bank version; unmatching requires group version/reason. Existing v1 400 validation and Page/error formats remain unchanged. Only accountants receive RECONCILE. Imported source amounts and posted lines have no edit/delete API.

### Implemented expense API

Phase 5 journal routes, draft mapping fields, review/posting/reversal actions, trial balance and bounded CSV export are listed in [PHASE_5_JOURNALS_POSTING.md](../PHASE_5_JOURNALS_POSTING.md). `JOURNAL_POST` is distinct and granted only to accountants. Draft financial sides are server-generated from the approved expense snapshot. Exact posting retries reuse the journal number/outbox; explicit `replacesId` is required for replacement generations after a posted full reversal. Read and mutation errors retain the established v1 envelope.

Phase 4 adds `/api/v1/expenses` (list/create/detail/versioned draft edits and lifecycle actions), categories/departments, immutable policy revisions, task decisions/delegations, role-aware summaries, approval inbox, and private notifications. [PHASE_4_EXPENSES_APPROVALS.md](../PHASE_4_EXPENSES_APPROVALS.md) lists routes, payload requirements, scopes, and state rules. Existing v1 Page and error envelopes are preserved as specified by ADR 0001; the aspirational problem envelope above is not silently substituted. Financial source fields are server-derived; unknown properties are rejected. Decimal input is normalized before replay comparisons. Stale versions return 409. Submitted policy/financial snapshots remain immutable after later revisions.

- Breaking changes require a new major API version or a documented migration period.
- Additive optional fields are normally compatible; clients must tolerate them in responses.
- Correlation IDs are accepted/generated and returned as `X-Correlation-Id`.
- Rate-limit responses include `Retry-After` where possible.
- Webhooks are signed, timestamped, replay-protected, idempotent, and processed asynchronously.

## Implemented sorting and OCR refinement

The optional allow-listed `sort=key,asc|desc` extension is now implemented for document/expense/journal/ledger/member/invitation/bank list routes. This supersedes fixed-order-only descriptions for these HTTP lists; Page/decimal-string envelopes and existing financial mutations remain unchanged. Document `q` searches filenames with literal wildcard escaping. `POST /documents/{id}/reextract` accepts the current version and only queues unreviewed CLEAN/REVIEW_REQUIRED documents within the existing attempt limit. Rejected originals and finalized reviews cannot be re-extracted. See [allowed fields, state rules and verification](../UI_SORTING_OCR_REFINEMENTS.md).

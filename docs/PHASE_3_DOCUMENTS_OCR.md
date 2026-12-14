# Phase 3: Document capture and free local OCR

## Workflow and trust boundary

The document inbox accepts receipts and invoices as PNG, JPEG, and PDF. Upload commits metadata and a durable processing job, returns 202, and leaves the original quarantined. Originals are stored in generated tenant/document paths with authenticated AES-GCM encryption, outside the frontend web root. A background worker sends the bytes only to the configured loopback FastAPI service.

The service authenticates the request, verifies the content hash, scans with Microsoft Defender on Windows or ClamAV on other hosts, then validates/rasterizes in a bounded child process. RapidOCR runs its bundled ONNX models on CPU. No cloud inference, payment, subscription, or external document transfer is used. Model/dependency installation is a one-time download from public package registries; document processing itself requires no external OCR endpoint.

OCR produces page text, normalized bounding quadrilaterals, recognition scores, and conservative candidates for merchant, ISO date, currency, reference, subtotal, tax, and total. Missing/ambiguous values remain missing. Every extraction requires human review. Scores are recognition output, not calibrated probabilities of financial correctness. General line-item interpretation, automatic vendor identity resolution, and broad language/layout guarantees are not claimed.

The review screen shows evidence alongside editable fields, allows downloading the safe original, and supports an image preview. PDF originals are downloaded rather than embedded as active page content. Confirmation creates a preserved document snapshot with actor, timestamp, extraction reference, review reason, duplicate acknowledgement, and validated exact totals. No expense approval, journal, balance, payment, or subscription is created by this workflow.

## Permissions

| Role | Read | Upload/retry | Confirm document review |
| --- | --- | --- | --- |
| OWNER | All tenant documents | Yes | All tenant documents |
| ACCOUNTANT | All tenant documents | Yes | All tenant documents |
| APPROVER | All tenant documents | Yes | All tenant documents; document review is separate from future expense approval |
| EMPLOYEE | Own documents | Own documents | Own documents |
| VIEWER | All tenant documents | No | No |
| ADMIN | No implicit document access | No | No |

Backend queries conceal unauthorized tenant/employee resources with 404. Active membership and permission are checked on each request and before/after background processing. Suspension prevents an in-flight result from being accepted. Administrative roles do not implicitly gain document evidence access.

## Public API

All routes require the normal access JWT and selected tenant. The table paths are prefixed with `/api/v1`.

| Method | Route | Contract |
| --- | --- | --- |
| POST | `/documents` | Multipart `file`, UUID `Idempotency-Key`; returns 202 and Location |
| GET | `/documents?status=&page=0&size=20` | Authorized page, newest first; max size 100 |
| GET | `/documents/{id}` | Metadata, job status, preserved extractions, review snapshots |
| GET | `/documents/{id}/content` | Authorized original, attachment/no-store/nosniff; 409 while quarantined/rejected |
| POST | `/documents/{id}/retry` | `{ "version": n }`; bounded retry, refuses reviewed or unsafe originals |
| POST | `/documents/{id}/reviews` | Exact fields, reason, duplicate acknowledgement, current version |

Upload keys are scoped to tenant and actor. Repeating the key/content/name returns the same record. Reusing it for different content/name returns 409. A content hash is a duplicate signal, not proof of a duplicate expense; duplicate reviews require explicit acknowledgement without exposing another document's identifiers.

Review command:

```json
{
  "merchant": "Synthetic Sample Store",
  "date": "2026-12-14",
  "currency": "LKR",
  "subtotal": "100.00",
  "tax": "18.00",
  "total": "118.00",
  "reference": "DEMO-001",
  "reason": "Compared every field with the original.",
  "duplicateAcknowledged": false,
  "version": 2
}
```

Monetary strings must fit the currency's minor units and storage magnitude. Subtotal and tax are nonnegative, total is positive, and subtotal + tax equals total exactly. Unknown JSON fields, stale versions, unsafe states, and duplicate warnings without acknowledgement fail. This initial workflow supports ordinary positive documents, not credit notes/refunds.

## Safety and limits

- Maximum upload 10 MB; at most 10 PDF pages, 12 million source-image pixels, and 2000 OCR lines per page.
- Filename, extension, declared media type, and magic bytes must agree; path separators and control characters are rejected.
- PNG/JPEG trailing payloads, corrupt/animated/oversized images, encrypted PDFs, active PDF actions/JavaScript/forms/attachments/links, malformed boundaries, and excessive PDF structures are rejected.
- Missing/failing scanners never count as clean. Scanner outages keep quarantine and allow retry; unsafe files cannot be downloaded or reviewed.
- Defender's ambiguous exit code 2 stays quarantined and retryable; it is not presented as a confirmed malware verdict. ClamAV's explicit infected result is terminal. Antivirus behavior follows the host's existing policy, which this application does not weaken or change. Environments requiring fully offline scanning should configure an offline scanner and host controls separately; application OCR itself uses no cloud inference.
- Organization development quota: 1000 documents and 500 MB of originals. These are safety caps, not a subscription plan.
- OCR/parser child timeout 120 seconds, scanner timeout 45 seconds, HTTP timeout 180 seconds; CPU threads are bounded. Deployment still requires OS sandboxing and memory/resource limits.
- Processing service binds to 127.0.0.1. Backend refuses a remote processor URL. HMAC covers timestamp, nonce, tenant/document/job identifiers, media, and SHA-256; replay cache is bounded and process-local. Durable backend lease checks prevent duplicate accepted results.

## Durability and state

Migration 003 creates `documents`, `extraction_jobs`, `extraction_results`, and `document_reviews`, all tenant-scoped with composite tenant/resource foreign keys. The job row is the initial transactional outbox. A lease/token fences each attempt; network/CPU work happens outside the database transaction. Abandoned leases recover after 240 seconds. Late/duplicate completion cannot replace a newer attempt. Every third failed attempt ends automatic retry; explicit retries are limited to six total attempts.

States: QUEUED → PROCESSING → REVIEW_REQUIRED → REVIEWED, with FAILED_RETRYABLE/FAILED_TERMINAL branches. Scan status is independently QUARANTINED/CLEAN/REJECTED. If safety passed but OCR failed, authorized users can enter and confirm fields manually. If scanning or safety validation did not pass, manual review cannot bypass quarantine. Reviewed originals cannot be reprocessed, and extraction/review history is not edited or deleted through the API.

## Local configuration and startup

Keep `DOCUMENT_STORAGE_KEY` (base64-encoded 32 random bytes) and `AI_SERVICE_SHARED_SECRET` (at least 32 bytes) in the ignored backend `.env`, alongside existing DB/JWT settings. The OCR startup script reads only the shared service configuration; Python receives no database or JWT credential. Preserve the storage key with any backup: losing it loses access to encrypted originals.

Install Python 3.11/3.12 dependencies into `ledgerpilot-ai-service/.venv`, then start the OCR service before the backend. See the service README and root startup commands. No Docker, paid model, or remote session is required.

## Verification completed 2026-12-14

| Check | Evidence |
| --- | --- |
| Backend and database | `scripts/verify.ps1 -UseCachedGradle` passed 27 tests on H2; the same suite passed on separate MySQL 8.0.44 `ledgerpilot_test` via `LEDGERPILOT_TEST_DB_*` |
| Local OCR/safety | 15 pytest tests passed; actual CPU OCR on PNG/JPEG/PDF, HMAC/expiry/replay/hash/size tests, unsafe image/PDF cases, scanner outage/ambiguous error handling, conservative field extraction and evidence |
| Frontend | TypeScript/Vite production build and oxlint passed |
| Dependency consistency | `pip check` passed; verified versions preserved in `requirements.lock.txt` |
| Actual running stack | Local backend applied/validated changeset 003 on MySQL; live PNG, PDF, and JPEG progressed from QUARANTINED/QUEUED to CLEAN/REVIEW_REQUIRED through the real scanner and OCR service |
| Browser | PDF and PNG uploads, automatic status updates, original download, image preview, field correction, duplicate acknowledgement, and confirmed snapshots passed; no expense/journal was created |
| Original integrity | Downloaded synthetic PDF SHA-256 matched the uploaded fixture byte-for-byte |
| Responsive/theme | 390px mobile had no document-wide horizontal overflow (375px available/document width with scrollbar); desktop 1440px showed side-by-side source/review; light and dark themes inspected |
| Runtime | Browser warning/error log was empty during the verified workflow |

The PDF recognition test initially exposed a joined `TOTAL118.00` label. Rules version 2 handles that boundary while preserving the source text. An initial Spring test-helper multipart type mismatch was fixed. Current tests pass; Python emits two dependency deprecation warnings (Starlette's test client/httpx and pypdf's legacy decompression-limit setting), not failures. General malware detection efficacy and broad OCR accuracy have not been established by these synthetic tests.

Untrusted processor output is structurally validated, including allowed field names, scores, page/line evidence, and normalized boxes. The browser only prefills financial/source fields; review notes and duplicate acknowledgement stay user-controlled. User edits survive later extraction updates, and switching document IDs resets the form/preview to prevent mixing sources. Source keys remain private; no raw service key, DB credential, or JWT secret enters the frontend.

The demo seed's earlier organization-array handling bug was corrected. Existing duplicate demo organizations were preserved and labelled as earlier seeds. Two subsequent seed runs kept the organization count stable, with no account/period duplication.

## Production boundaries (remaining)

This is a local development implementation. Production requires a reviewed sandbox, TLS/service identity if the processor moves off-host, durable shared replay protection, encryption-key management/rotation, private object storage where appropriate, scanner signature management, retention/deletion, backup restore, malware evaluation, and extraction accuracy testing on consented data. Existing sample fixtures are synthetic and do not establish generalized OCR accuracy or legal tax treatment.

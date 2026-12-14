# LedgerPilot local OCR service

Free CPU OCR and document safety service for the Phase 3 inbox. FastAPI runs only on loopback, receives authenticated backend jobs, scans originals, validates bounded images/PDFs, and runs RapidOCR's bundled ONNX models. It returns candidates, recognition scores, page text, and bounding boxes. It has no database access, financial posting authority, paid API, or cloud document destination.

## Install

Use Python 3.11 or 3.12. From this directory on Windows:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.lock.txt
```

Runtime requirements are in `requirements.txt`; development requirements add pytest/httpx. The wheel includes its OCR models, so no document or model request is sent to an inference provider at runtime. CPU execution needs no GPU.

Install Poppler's `pdftoppm` from a reputable distribution and put it on PATH, or set `PDFTOPPM_PATH`. On this development machine Poppler is already available. Windows uses its existing Microsoft Defender scanner; other hosts require a configured `clamscan` with working signatures. Set `DOCUMENT_SCANNER_PATH` if the executable is elsewhere. The service fails closed when scanning is unavailable. No antivirus protection is disabled.

## Start

Configure a random `AI_SERVICE_SHARED_SECRET` of at least 32 bytes in the ignored backend `.env`; Spring and Python must use the same value. From the repository root:

```powershell
.\scripts\start-ocr.ps1
.\scripts\start-backend.ps1 -UseCachedGradle
```

Run the two commands in separate terminals. The OCR service listens at `http://127.0.0.1:8000`; `/health` reports configuration without paths or secrets. Backend uploads are queued even during outages. Python receives only the shared service secret and scanner/renderer settings from the startup script, not DB or JWT credentials.

## Tests and synthetic sources

```powershell
.\.venv\Scripts\python.exe -m pytest tests -q
```

Tests cover candidate evidence and arithmetic, authentication/hash/expiry/replay/size checks, fail-closed scanner behavior, malformed/polyglot image rejection, PDF active-content/encryption/page limits, and real CPU OCR on synthetic PNG/JPEG/PDF receipts. Test-only processor/scanner substitutions never appear in runtime profiles.

Synthetic fixtures can be regenerated with `python scripts/make_sample_documents.py`; they contain no real purchase, personal information, or tax advice. Their expected total is 118.00. Passing these fixtures is a regression check, not a broad receipt-accuracy claim.

## Contract and limits

`POST /internal/v1/extract` takes raw image/PDF bytes and HMAC-signed headers. Timestamp, nonce, tenant/document/job UUIDs, content type, and SHA-256 are signed in that order, separated by newlines. Reject requests older/newer than five minutes, repeated nonces, unsupported/oversized content, and hash mismatches. Public API docs are disabled. Bind one worker on loopback; the bounded replay cache and concurrency gate are process-local.

The backend is the durable authority. Its lease token fences retries and immutable extraction versions. A 200 service response can still contain a safe typed processing failure; it never means financial approval. Money candidates are decimal strings. Missing/ambiguous fields stay missing. All documents require human confirmation before becoming a reviewed document snapshot.

See [Phase 3 report](../docs/PHASE_3_DOCUMENTS_OCR.md) and [ADR 0002](../docs/decisions/0002-local-document-processing.md) for limits, states, safeguards, and production gaps. No Docker is introduced in this phase. Production still requires OS sandboxing, resource isolation, key management, recovery, retention, and broader document/language evaluation.
Phase 7 security verification updates Pillow to 13.0.0 and development pytest to 9.0.3. The locked environment still passes all 15 local safety/extraction/real PNG/JPEG/PDF OCR tests and `pip check`. The free current OSV audit is driven from the repository's local release gate; only public package names/versions are sent. OS sandbox/egress and broad adversarial accuracy acceptance remain production gates. See [Phase 7](../docs/PHASE_7_LOCAL_READINESS.md).
The local parser now runs in a Windows Job Object with memory/CPU/process-count limits, bounded output, suspended attachment and descendant cleanup. It receives a minimal environment without application credentials. All 30 Python tests and actual signed scanner/OCR calls pass for PNG/JPEG/PDF. This is resource containment, not OS-identity or network isolation; health exposes those limits separately and launch checks retain the open findings. Unsupported containment fails closed. See [the runbook](../docs/operations/OCR_CONTAINMENT.md) and ADR 0007. No new runtime dependency is required.

## Invoice layout and equivalent-label support

`invoice-rules-3` adds versioned English label aliases, same-page column association, joined-word normalization, unambiguous date/number formats, alternative/conflicting values and bounded sideways-page fallback. Original text/coordinates and earlier extraction versions remain. No missing tax, ambiguous currency, human review or approval is inferred away. Static PDF/image limits and scanner/resource containment are unchanged; active-content/encrypted/over-limit PDF rejection reasons are explicit. See [implementation and local evidence](../docs/UI_SORTING_OCR_REFINEMENTS.md). Generate the synthetic evaluation variants with `scripts/make_invoice_variants.py`; no real invoices are checked into the evaluation set.

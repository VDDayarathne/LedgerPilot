# ADR 0002: Private document intake and free local OCR

Status: Accepted. Date: 2026-12-14.

## Context and decision

Phase 3 requires asynchronous document intake, safe private storage, recoverable jobs, evidence, and human review. The user explicitly requires zero spending and local OCR. Keep orchestration in the Spring modular monolith and run a separate loopback-only Python/FastAPI processor. Use RapidOCR's bundled ONNX models on CPU, Pillow for image validation, pypdf for PDF safety inspection, and Poppler for bounded page rasterization. No document is sent to an external API and no paid model is configured.

The cohesive `documents` capability owns metadata, durable extraction jobs, immutable extraction versions, and append-only human review snapshots. This implements the previously planned documents/extraction boundaries as one initial capability to keep their transaction invariants together; no completed module API is changed. Internal interfaces isolate encrypted storage and processing adapters so later extraction specialization need not expose repositories.

## Controls

Accept only bounded PNG, JPEG, and PDF files with consistent filename, declared media type, and magic bytes. Generate all storage keys; keep originals AES-GCM encrypted outside web roots. Scan with the existing local Microsoft Defender executable (or configured ClamAV on other hosts) before decoding or rendering. Missing scanners fail closed; no bypass or clean-file stub exists in application profiles. PDF active content, embedded files, encrypted PDFs, excessive pages/pixels, malformed images, and trailing image payloads are rejected. Parsing/OCR run in a short-lived child process with a hard timeout; production still needs OS-level sandboxing and deployment threat review.

Authenticate internal requests with an HMAC over identifiers, nonce, timestamp, media type, and content hash. Bound clock skew, reject nonce replays, cap request/response sizes, and require a loopback processing URL in this local implementation. The Python service has no database credentials or public file route. HTTP on loopback is a deliberate local-only exception to the production TLS requirement.

The database job is the initial transactional outbox: upload metadata and the job commit together; a scheduler claims jobs using database locks, a lease, and a unique lease token. No broker is needed. Calls occur outside database transactions. Finalization checks the lease so expired attempts cannot overwrite newer attempts or human reviews. Bounded automatic backoff and explicit retries recover outages. Actor membership is revalidated before background processing. Reviewed documents cannot be reprocessed.

All extracted data remains advisory. Persist evidence and scores as immutable extraction versions. Human confirmation creates a separate reviewed snapshot with exact decimal and currency/date/arithmetic validation and an audit event. This is document review, never expense approval, journal posting, or payment authorization. Low-confidence or absent fields stay visibly unfilled. No generalized line-item interpretation or vendor identity lookup is claimed until implemented and evaluated.

## Alternatives and consequences

Cloud OCR violates the current local/zero-spend requirement. Tesseract is free but not installed; the CPU ONNX wheel supplies portable model files without a system installer. Redis/RabbitMQ add unnecessary infrastructure for one local worker. A memory-only task loses work at restart. Storage encryption requires an externally supplied stable 32-byte key; losing it makes originals unrecoverable. Antivirus and OCR quality are not guarantees, and production isolation, key management, retention, malware evaluation, and broader language/layout accuracy remain release gates.

## Migration and rollback

Append-only changeset 003 adds tenant-owned documents, jobs, extraction results, and reviews with tenant-consistent foreign keys. Do not remove those tables or stored originals to roll back a UI. Disable scheduling and hide capture if needed, preserve encryption keys and data, and correct forward with a new migration.

# Server sorting, table migration and local OCR refinement

## Delivered UI/table changes

All implemented paged operational list tables now use `DataTable`: documents, expenses, journals, chart of accounts, accounting periods, tax codes, members, invitations, bank transactions, posted bank lines and statement imports. Columns with a server sort key have keyboard-operable headers and `aria-sort`; unsupported/computed columns do not pretend to sort. Sorting resets to page zero and clears export selection. Tenant/actor restrictions remain in the database queries, and sorting is applied **before** pagination with an ID tie-breaker. Retrieval failures hide stale rows instead of leaving an endless loading state.

Duplicate preview records and trial-balance accounts also migrated. These are complete bounded API responses, so their display pagination is explicitly local. Trial-balance totals remain whole-report totals. Selecting preview rows for export never acknowledges duplicates or enables a blocked commit. Bounded journal lines, saved allocations, currency summaries and immutable history keep their specialized semantic tables/cards; they are not paged server resource lists.

## Read API extension

Optional `sort=key,asc` or `sort=key,desc`; invalid keys/directions return HTTP 422 `INVALID_SORT`. Keys map to allow-listed entity/projection properties; client expressions never enter a query. Existing Spring Page and decimal-string response envelopes remain unchanged. Defaults retain existing primary order. Bank transaction requests without sort retain the original full default ordering.

| Endpoint under `/api/v1` | Allowed keys |
| --- | --- |
| `/documents` | `filename`, `createdAt`, `status` |
| `/expenses` | `merchant`, `date`, `total`, `status`, `createdAt` |
| `/journals` | `date`, `status`, `description`, `createdAt` |
| `/ledger/accounts` | `code`, `name`, `type`, `active` |
| `/ledger/periods` | `name`, `startDate`, `endDate`, `closed` |
| `/ledger/tax-codes` | `code`, `name`, `rate`, `active` |
| `/members` | `displayName`, `email`, `role`, `status`, `createdAt` |
| `/invitations` | `email`, `role`, `status`, `expiresAt`, `createdAt` |
| `/bank-accounts/{bank}/transactions` | `date`, `amount`, `externalId`, `description` |
| `/bank-accounts/{bank}/ledger-lines` | `date`, `journalNumber`, `description` |
| `/bank-accounts/{bank}/imports` | `filename`, `createdAt`, `status` |

Documents additionally accept `q` (filename search, at most 160 characters, literal wildcard escaping). Page limits are unchanged for financial/document lists; membership lists explicitly enforce size 1–200 and public sort keys instead of accepting arbitrary Spring property paths.

A regression exposed equal SQL timestamps for reconciliation confirmation/unmatch events. The read query now orders equal timestamps by the known causal action order and ID. The test deliberately ties those timestamps. No production history was rewritten.

## OCR diagnosis and changes

The existing transfer receipt was already `REVIEW_REQUIRED`/`CLEAN`, but rules v2 populated only merchant/currency. Two other PDFs were `FAILED_TERMINAL`/`REJECTED` before extraction. These are distinct outcomes, not a single generic OCR failure.

`invoice-rules-3` now recognizes equivalent English labels (supplier/vendor/seller; bill/invoice/reference; subtotal/net/taxable value; tax/VAT/GST; grand total/invoice total/net payable/amount paid/transaction amount). It associates separate label/value cells by geometry on the same page and preserves both evidence locations. Joined OCR words, unambiguous numeric/month-name dates, decimal-comma/grouped formats and whole amounts are normalized with Decimal. Ambiguous currencies/dates/numbers, conflicting totals, credit notes and payment evidence are flagged. Tax is never inferred as zero from missing evidence; paid/remaining totals do not silently replace a higher-priority invoice total. Alternative candidates remain inspectable and backend-validated against actual page text/boxes.

The worker adds bounded 90°/270° orientation fallback for poor or vertically oriented recognition (at most four additional passes per document). Reading geometry is separate from original-source evidence coordinates. Existing scanner, parser bounds, process/CPU/memory/output limits, quarantine and maximum ten pages remain. No model download, paid API, cloud OCR, automatic approval or posting.

PDF safety now reports `PDF_ACTIVE_CONTENT`, `PDF_ENCRYPTED` or `PDF_PAGE_LIMIT` where applicable. These remain rejected. The UI explains safe re-upload options; it does not open or process rejected originals. The older generic failures are not retrospectively assigned an unproven specific cause.

## Review workflow

- Upload success links directly to processing/review, even when list filters hide the new row.
- Actual upload/safety/extraction/review stages and a prominent **Review and correct fields** link make the editable form discoverable on desktop/mobile. Missing fields never prevent opening review after safety clears.
- `POST /documents/{id}/reextract` accepts `{version}` and queues a new attempt only for an unreviewed, CLEAN document in REVIEW_REQUIRED. Current permission/ownership, optimistic version, and the existing six-attempt ceiling apply. It cannot modify finalized reviews or bypass quarantine. Prior extraction versions and unsaved review edits are preserved.
- A new result arriving during edits is announced. Applying it requires explicit replacement confirmation; cancelling keeps edits.

## Verification — 14 December 2026

- Backend: 92 tests, including numeric 2/10/100 amount ordering, stable paging, malicious/unknown sorts, bank/projection/member sorts, actor/tenant isolation, re-extraction ownership/state/version/quarantine restrictions, optional evidence validation and deterministic reconciliation history ties.
- Frontend: production build, lint and four exact-financial-display/CSV-safety tests.
- OCR: all 40 tests pass in the full CPU/containment suite; `pip check` passes. Two upstream deprecation warnings remain (FastAPI/Starlette test client and pypdf legacy configuration); neither is a test failure. Coverage includes real PNG/JPEG/PDF and synthetic column, sideways and two-page invoices. No accuracy claim is made for arbitrary documents or unsupported scripts.
- Live local MySQL/API: `scripts/verify-ui-ocr-local.py` exercised all 11 sorted endpoints in both directions with page-size changes and invalid-key rejection. Three synthetic uploads passed scanning, contained OCR, backend structural validation and reached REVIEW_REQUIRED using rules v3 with correct date/currency/subtotal/tax/total.
- Re-extracted the existing unreviewed transfer receipt: fields increased from merchant/currency to merchant/currency/date/total, with previous evidence retained. Subtotal/tax remain missing; payment evidence is not automatically treated as a tax invoice. Its review was not confirmed.
- Browser: desktop 1440×1000 and mobile 390×844. Checked filename search, ledger/name/tax sorts, bank amount/posted-line/import/member sorting, duplicate conflict controls, selected CSV export, trial-balance totals and full-response pagination. Two browser uploads brought the demo inbox to 13 documents, allowing real page 2→sort→page 1 verification across the full result set.
- Compared the synthetic two-column invoice with its image and saved its reviewed snapshot. On a sideways invoice, reran OCR with an unsaved merchant edit, verified preservation, cancelled replacement, then explicitly applied the new candidates. No financial approval, posting, reconciliation or permission change was made. A final additional browser PDF upload verified the new direct tracking link and automatic transition to editable review, leaving 14 demo documents in total; only the synthetic column-invoice review was confirmed.

## Reproduce locally

Use `scripts/verify.ps1 -UseCachedGradle` for the full baseline, or run Gradle tests, frontend build/lint/Node tests and `.venv/Scripts/python.exe -m pytest tests -q` in their application directories. The opt-in `scripts/verify-ui-ocr-local.py --queries-only` repeats read-only sorting checks without uploading anything. Omitting that flag also tests synthetic uploads. The script requires `LEDGERPILOT_REVIEW_EMAIL` and `LEDGERPILOT_REVIEW_PASSWORD` from the operator environment; never commit them. It uploads only named synthetic fixtures, never confirms reviews or financial decisions. Optional `--reextract <id>` explicitly queues one existing unreviewed document. It creates demo records; it is not a production load test.

## Files, migrations and limits

Backend: `common/api/ListSort`, accounting/document/expense/posting/reconciliation list services/repositories/controllers, tenant list boundaries, extraction validation and targeted integration tests. Frontend: `DataTable` plus the six workspace/settings page modules and shared stylesheet. OCR: extraction/worker rules, synthetic fixture generator/fixtures and tests. Documentation: this report, API conventions, OCR README, design system and roadmap.

No database migration or financial authorization change. Existing uncommitted UI work is preserved. Everything runs locally; no spending or deployment. Autosave/resume, wider accessibility automation, vendor/invoice lifecycle and budget domains remain the separate previously documented UX/product backlog. Unsupported scripts, unreadable originals, genuinely ambiguous values and active/encrypted/over-limit PDFs require human correction or a supported safe replacement.


Final runtime: backend and OCR restarted locally with this implementation; both application listeners verified at 127.0.0.1 (8080 and 8000). Read-only sorting verification was repeated against the final running MySQL-backed backend and passed for all 11 endpoints. The last browser inspection showed no captured console errors. No production-readiness conclusion is implied.

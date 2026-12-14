# Implemented workflows and limits

| Workspace | Use | Human boundary |
| --- | --- | --- |
| Documents | PNG/JPEG/PDF intake, bounded safety checks, versioned local OCR, candidates and review fields | Verify each field with the original; OCR confidence is not accuracy or approval |
| Expenses | Reviewed-source drafts, exact allocations, category/department, submission and versioned policy/history | Authorized reviewers decide; submitter cannot grant their own approval |
| Journals | Approved-source balanced drafts, review, immutable posted numbering, full linked reversals/replacements | Authorized accountant explicitly posts; open periods and valid mappings required |
| Banking | Existing local bank mapping, CSV preview, exact/possible duplicates, matching against posted bank lines | Review duplicate decisions; accountant confirms/unmatches with reasons |
| Financial activity | Trial balance-derived debit/credit movements, date filters and exports | These are not profit, cash-flow certification or statutory financial statements |
| Settings | Organization, people, policies, account security | Do not alter access, credentials or security merely to unblock a workflow |

Document limits: PNG/JPEG or PDF, up to 10 MB and configured 10-page PDF bound. More than one invoice in a file, handwriting, unusual languages/layouts and poor scans may require manual correction. Synonym and spatial parsing improve suggestions but do not guarantee recognition. Unsafe, encrypted, malformed or unsupported sources can be rejected.

Bank CSV: UTF-8, up to 1 MiB/1,000 data records, exact header `transactionId,date,description,reference,amount,currency`, ISO dates and signed decimal amounts without grouping separators. Positive is incoming; negative is outgoing. Base-currency posting/reconciliation only. Preview is separate from commit. Table selection controls export, not duplicate acknowledgment.

Backend permissions remain authoritative. Owner/admin are not interchangeable with accountant; an owner cannot bypass accountant-only posting/reconciliation by using an agent. No real bank connection, fund transfer, invoice payable/receivable lifecycle, budgets, statutory reporting, subscription service or hosting is supplied. Do not fabricate those features in buyer-facing descriptions.

The application keeps documents/CSV encrypted locally and records versioned review and append-only financial history. Those properties do not replace an independent production security/legal assessment or a buyer's backup/retention responsibilities.

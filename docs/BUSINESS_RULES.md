# Business rules

The canonical financial principles remain [workflows/ACCOUNTING_RULES.md](workflows/ACCOUNTING_RULES.md). These are the rules enforced by the new setup workflow.

- Accounts are unique by tenant and code. Codes contain 1–20 uppercase letters, numbers, underscores, or hyphens and begin with a letter or digit.
- Codes and account types cannot be edited. Names and active status can change with the current version.
- An account used by an active tax code cannot be deactivated.
- Periods use inclusive dates. Shared boundary dates overlap. Adjacent periods may end January 31 and start February 1.
- Period dates and names are preserved. Close/reopen changes require a nonblank reason and the latest version. Closed periods fail the open-date validation port.
- Tax rates are explicit decimal strings with at most four fractional digits, from 0 to 100. Rates and mappings are immutable; corrections require deactivation and a new code.
- Recoverable input tax maps to an active ASSET account. Payable output tax maps to an active LIABILITY account. Both must belong to the same tenant. Nonrecoverable input tax and jurisdiction-specific treatment are future scope.
- Money inputs reject unsupported currency precision and implicit rounding. Addition requires matching currencies. Percentage tax rounds once at the currency minor unit using HALF_EVEN. Currency XXX is rejected.
- OWNER and ACCOUNTANT can read/manage setup. VIEWER can read. ADMIN manages organization access without implicitly acquiring ledger privileges; EMPLOYEE and APPROVER do not read setup.
- Every setup mutation is authorized, transactional, tenant-scoped, version checked when updating, and audited.

These controls do not implement double-entry posting. Balanced journals, posting authority, approved sources, immutable posted lines, idempotency, and reversals must be delivered and tested in Phase 5.

## Document capture and review

Uploads stay quarantined until malware scanning and content validation pass. OCR output is advisory and versioned. An authorized person must compare the original and confirm exact totals; missing fields are never invented. Duplicate content requires explicit acknowledgement. OCR cannot prefill a review reason or duplicate consent. Employees see their own documents; permitted reviewers/viewers can inspect tenant documents. Suspended uploaders cannot complete background processing. Leases and optimistic versions block late results and stale reviews. Confirmed snapshots cannot be retried or silently overwritten. They are not expense approvals or journals. See the Phase 3 report for positive-document amounts, quotas, retry ceilings, and production boundaries.

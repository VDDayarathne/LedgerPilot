# Implementation roadmap index

The canonical milestone tracker is [ROADMAP.md](ROADMAP.md). Verification evidence belongs in [IMPLEMENTATION_PROGRESS.md](IMPLEMENTATION_PROGRESS.md).

| Order | Work | Dependency |
| --- | --- | --- |
| 1 | Identity, membership, sessions, tenant isolation | Existing Phase 1, with runtime fixes from this iteration |
| 2 | Accounts, periods, tax mapping, money, live setup UI | Implemented this iteration; see verification record |
| 3 | Private document intake, safety checks, durable jobs, free local OCR/FastAPI, human review | Implemented locally in Phase 3; verification in progress report |
| 4 | Expense lifecycle, categories/departments/project labels, configurable approvals | Implemented locally; Phase 4 report and progress record contain verification |
| 5 | Balanced journals, accountant posting, full reversals/replacements, trial balance/CSV | Implemented locally; Phase 5 report/progress contain verification; FX/expanded statements remain later scope |
| 6 | Bank CSV import, duplicate control, reconciliation/history | Implemented locally; Phase 6 report/progress contain verification; base currency and canonical CSV only |
| 7 local | Security hardening, encrypted backups/recovery, monitoring, local release gate | Local Phase 7 report/progress records; deployment and launch acceptance tracked separately |
| 7 launch | Hosted infrastructure, off-device recovery, independent security/accessibility/legal acceptance | Deferred; no hosted job, paid service or deployment activated |
| Later | Expanded invoices/receivables, vendors/customers, budgets, assistant, subscriptions/PayHere | Explicit product backlog and secure financial foundation |

Paid model endpoints, paid storage, merchant onboarding, live payments, and public deployment remain deferred under the current zero-spend instruction. Free local implementation can continue without those services. No missing module is DONE merely because its architecture is documented.

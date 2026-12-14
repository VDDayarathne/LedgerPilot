# UI/UX screen improvement plan

The audit covers the implemented routes and source components. Browser baseline: sign-in, workspace selection, overview and document inbox at mobile width. Implemented workspace routes were subsequently inspected in the browser; detailed coverage and limits are recorded in UI_DESIGN_SYSTEM.md.

| Screen | Current problem | Planned presentation / verification |
| --- | --- | --- |
| Sign-in, registration, recovery, verification, invitation | Inconsistent submission feedback and labels | Shared auth form states; keyboard/error/retry checks |
| Workspace selection | Loading can resemble an empty workspace | Explicit loading, guarded selection/create |
| Overview | Setup prompts dominate an established workspace | Relevant workflow shortcuts and date-filtered posted financial data |
| Ledger setup | Separate modal/table implementations | Shared dialog conventions, searchable account selection, table utilities |
| Document inbox | Wide table, upload transfer has no measured progress | Responsive data table; real upload byte progress; status filters |
| Document review | Long source/evidence form | Preserve split review; full-screen source viewer; unsaved-edit protection |
| Expenses list / new | Dense table and long creation form | Server pagination; guided source/details/review workflow; draft controls |
| Expense detail / approval settings | Long sequential sections | Detail/history tabs and explicit, reasoned decisions; no automatic approval |
| Journals list / new / detail | Dense financial forms and history | Visible balancing, source/detail/history workspace; preserve posting controls |
| Banks / transactions / import review | Repeated tables and competing controls | Consistent filters/tables; duplicate review remains explicit |
| Reconciliation match / detail | Long selection lists and allocation sections | Split matching workspace, clear allocation balance and immutable history |
| Organization / people / profile | Inconsistent form feedback and destructive confirmations | Shared feedback, guarded submissions, clear permission boundaries |
| Session expired / denied / unknown route | Sparse recovery choices | Explicit recovery navigation |

## Delivery order
1. Tokens, responsive shell, reusable accessible dialog and data table; document inbox migration.
2. Real-data reporting/overview and accounting workspaces.
3. Expense/document review and form navigation/drafts.
4. Identity/settings forms and full browser regression.

## Constraints
No paid services, hosting, deployment, invented financial data, or UI-only authorization. Money remains decimal strings; backend enforces financial decisions. Vendor, invoice lifecycle and budget monitoring have no domain APIs in the current application: do not invent records or utilization figures. They require separately implemented domain contracts before a truthful workspace can ship.

## Verification log
- Baseline: mobile sidebar uses horizontal scrolling, consumes substantial vertical space, and overview cards overflow at narrow widths.
- Implementation and verified coverage are recorded in UI_DESIGN_SYSTEM.md; this plan is not a claim that every row has shipped.

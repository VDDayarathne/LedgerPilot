# Configurable expense fields and conditional validation

## Scope and use

Owners/accountants open **Expense settings → Configure expense forms & rules** (`/app/expense-forms`). Build text, whole-number, exact-decimal, date, dropdown and yes/no fields. Each has a stable key, label, description, optional base requirement and appropriate length/range/choice validation. Reorder/remove fields in a draft. Save a reasoned immutable draft, test the definition against preview inputs, and publish explicitly from version history. Copy any revision to revise or restore it. Only the current publication may be deactivated; older definitions are never silently reactivated.

Conditional groups use **ALL (AND)** or **ANY (OR)**, up to ten comparisons per group. Supported facts: expense category, department, currency and reviewed total. Category/department/currency permit equals/not-equals; totals also permit greater-than, at-least, less-than and at-most. A field may have independent visibility and conditional-required groups. A visible field is required if its base requirement OR its required group matches. Hidden fields are not required; existing hidden answers are retained and type checked. A required yes/no field requires an explicit boolean value; it does not mean the answer must be Yes.

Preview is advisory and creates no expense. Backend preview returns per-field visible/required state, explanations and error messages. It uses the same evaluator as expense submission. No arbitrary code, scripts, SQL, regex expressions or financial calculations are accepted as rule definitions. Negative/custom numeric answers are allowed within configured bounds; core reviewed totals and posting amounts retain existing restrictions. Exact decimals allow at most 15 integer and four fractional digits, without silent rounding.

## Expense lifecycle

New expenses pin the current published form. Drafts can save missing required answers, but supplied answers must have valid types/ranges/choices. At submission, the server uses the saved category/department and immutable reviewed currency/total, revalidates the pinned definition and required answers, and fails before creating a run/task/notification if invalid. Client-supplied preview totals cannot change the actual validation context.

If a new form is published or the current form is deactivated, editable expenses must explicitly **Check current form → Adopt current form → Save draft** before their next submission. Matching keys retain answers; removed keys are dropped from the editable draft after explicit confirmation, while earlier history retains them. New field types/ranges still validate preserved answers. Edits are not silently adopted or discarded. Invalid/stale saves preserve the user's editor and show backend feedback. Submitted/approved attempts continue with their saved form definition, answers and evaluation; later publications do not change them. Rejected/withdrawn claims must meet current requirements when resubmitted. Existing expenses with no custom form remain readable without invented history.

Expense detail, approval-attempt snapshots and history render custom evidence by its saved labels and revision. Financial source values, line allocations, approval assignments, posting and reversals retain their established contracts and permissions.

## Persistence and API

Migration **011-expense-forms** adds `expense_forms` (tenant-scoped immutable definitions/revisions, state, actor, reason and publication timestamp) plus nullable `expenses.form_revision_id` / `custom_values_json`. Same-tenant composite FK protects revision references; existing rows remain null. Core financial columns remain relational. Existing expense/run/history payloads gain nullable `customForm` evidence; old saved snapshots deserialize with null evidence.

Expense `fields` commands optionally add `formRevisionId` and `customValues` (map of up to 30 stable keys to strings of at most 1,000 characters; booleans are `"true"`/`"false"`). Omitted answers default to an empty map. Unknown keys, foreign/unpublished revisions and stale form usage cannot bypass validation. Domain errors include structured `fields` messages; existing API error shape is retained.

`/api/v1/expense-forms`:

- GET `/current`: EXPENSE_READ, current definition and `canManage`.
- GET paged history: EXPENSE_CONFIGURE, `page`/`size` (1–100).
- POST draft: `{definition, reason}`; immutable draft, 201.
- POST `/preview`: `{definition, context, values}`; validates the definition and returns evaluation without persistence.
- POST `/{id}/publish` or `/{id}/deactivate`: expected `{version}`; stale/repeated transitions conflict, 409.

Mutations serialize under the tenant operation lock and audit in the same transaction. Cross-tenant IDs/indirect category/department conditions are scoped; other tenant resources are concealed. Existing EXPENSE_CONFIGURE permissions remain owner/accountant; this change does not grant administrators financial settings access. System/organization/personal presentation preferences cannot override these requirements.

## Deliberate limits

This completes the configurable expense-field and conditional-validation slice. File/multi-select/repeating fields, per-field permissions/defaults, rules over other custom answers, branch dimensions, effective-date scheduling, approval-routing actions and generalized rules for other domains remain future extensions. Existing reviewed-source attachments and approval policies continue to provide evidence/routing controls. Nothing here initiates payments, spends money or deploys services.

## Verification — 2026-12-15

- Full backend suite: **111 tests, zero failures/errors/skips**, Java 21 with cached Gradle 9.2.1, `test` on H2 with all eleven Liquibase changesets. Eight new integration journeys cover conditional rejection/correction/submission/approval, immutable in-flight evidence after new publication, explicit adoption/history, tenant/role/indirect-reference isolation, numeric/date/choice/boolean/null/unknown-key validation, explainable preview, unsafe/invalid definitions, stale/concurrent publication, deactivation and legacy drafts. Existing financial/auth/OCR-contract regressions passed. The pinned wrapper was unchanged.
- Frontend: `npm run build`, `npm run lint` and `node --test tests/*.test.mjs` pass cleanly. Eight frontend tests include four new exact-threshold/AND-OR/visibility/adoption checks plus existing financial display and CSV checks.
- Database: verified encrypted local backup before migration; migration 011 succeeded on local MySQL 8.0.44 in 1,051 ms, followed by Hibernate validation and backend startup. The automated suite used H2; the full suite was not rerun on an isolated MySQL test database.
- Live browser, real MySQL: built revision 1 through the UI with a conditional Project code requirement (Office category AND reviewed total at least 100). Backend preview failed without the answer and passed with it. Created a real draft from the already-reviewed synthetic layout fixture without the required custom answer; submission failed transactionally with a field error. Saved the answer and submitted successfully through the existing two-stage workflow.
- Published revision 2 with a bounded whole-number field. The submitted claim and its saved approval snapshot still displayed revision 1 and its answer. Withdrew/reopened the synthetic claim, confirmed a stale form save was blocked, adopted revision 2 explicitly, confirmed matching answers survived, rejected 101 against a maximum of 100, corrected to 25 and saved. The historical attempt continued to display revision 1.
- Browser responsive verification: 1440px desktop and 390px mobile, light/dark themes; rule controls stack on mobile and use available desktop width. Mobile document width measured 375px inside the 390px viewport. Checked inline errors, saved evidence, confirmation dialogs and Keep editing/discard protection. Temporary viewport override was reset.
- Cleanup: the synthetic claim EXP-64848498 is **CANCELLED**, both test definitions remain auditable, and **no custom form is currently published**. No existing approval policy or financial record was edited. No posting, transfer, payment, paid service or deployment was performed.
- `git diff --check` passes (line-ending warnings only). No unresolved test failure remains. Browser approval completion was covered by automated integration rather than voting as other live demo users.

## Changed files

Backend: new `expenses/application/FormContracts.java`, `ExpenseFieldRules.java`, `ExpenseForms.java`; `expenses/domain/ExpenseForm.java`; `expenses/persistence/ExpenseFormRepository.java`; `expenses/api/ExpenseFormController.java`. Extended `ExpenseContracts.java`, `ExpenseService.java`, `ExpenseRecord.java`, `common/api/ApiException.java` and `ApiExceptionHandler.java`. Added migration 011 and its master include; added `ExpenseFormsIntegrationTests.java`.

Frontend: new `pages/ExpenseForms.tsx`, `components/DynamicExpenseFields.tsx`, `components/expenseFieldRules.mjs` and its type declaration, `tests/expense-fields.test.mjs`; updated `pages/Expenses.tsx`, `App.tsx` and shared `design-system.css`. Documentation: ADR 0009, this contract/verification report, README, roadmap, progress and dynamic-plan status. Earlier master-data/configuration and Agensi changes already in the working tree were preserved.


# Visual approval workflows, conditional routing and previews

## Use

Owners/accountants open **Expense settings → Open visual workflow builder** (`/app/approval-workflows`). Create a workflow or revise a published latest family revision. Configure base matching filters, additional AND/OR conditions, ordered visual stage cards, role/named assignments, voting methods, optional stage conditions, controlled delegation and in-app reminders. Move stages earlier/later with explicit keyboard-accessible buttons; edit each stage in a drawer. Keep at least one unconditional stage.

The visual route is an ordered conditional path: every included stage runs sequentially; assignees within a stage vote in parallel. A nonmatching stage is skipped, not rejected. An ANY stage needs one vote; ALL needs every eligible assigned person captured at submission; QUORUM needs the configured fixed count. Rejection/information requests close the attempt as before. Submitters never vote on their own claims.

Choose a hypothetical submitter, category, department, currency and exact total, then **Preview draft workflow**. Preview compares this candidate against active policies, excluding the family it would replace. It explains unmatched filters, priority ties, stage skips, eligible assignees and quorum. UI publication requires a fresh ready preview that selects the candidate. Changing inputs invalidates the visible preview. Existing backend publication validation remains authoritative; a preview is not a permission or reservation.

Expense detail also provides **Preview saved approval route** for authorized editable claims. This uses saved backend facts, never editable preview amounts. Submitted attempts show **Saved routing evidence** instead. Draft edits have an unsaved-change guard; publishing remains an explicit confirmed action. Draft authoring is local unsaved state until publication, not a persisted workflow-draft system.

## Matching and security

The existing lowest numeric priority wins. Ties at the winning priority, no matching policy, unavailable assignees or an empty execution route block submission. Existing base filters are combined with additional policy conditions; group mode ALL/ANY combines only the group's comparisons. Optional stage conditions use the same bounded comparison model. Categories/departments/currencies allow EQ/NE; reviewed totals additionally allow GT/GTE/LT/LTE using BigDecimal. No code, SQL, arbitrary expressions, custom-answer comparisons, branch assignment, loops or automatic approval is introduced.

All policy/stage references and selected preview submitters are tenant scoped. Manager previews require EXPENSE_CONFIGURE (existing owner/accountant). Saved-expense previews use normal expense visibility; employees cannot preview another submitter's expense by guessing its ID. Directory data for hypothetical submitters is returned only to configurators, with the existing 200-member bound. Permission, role, self-approval, delegation and one-vote checks remain enforced on every decision.

## Historical integrity

Migration 012 adds nullable `approval_runs.routing_json`. Existing rows and their policies, expense snapshots, assignments and votes are preserved. Legacy voting defaults to QUORUM; absent condition groups mean always included. New submissions freeze original and executable definitions, source/execution stage numbers, matching explanations, excluded/assigned people and quorum alongside the existing run. Decisions use the executable saved policy and task rows, not current policy definitions or newly evaluated conditions. ALL counts cannot shrink silently after membership changes; ineligible people still cannot vote.

## Additive API contracts

- PolicySpec and StageSpec gain nullable `conditions` groups; StageSpec gains `voting` (`ANY`, `ALL`, `QUORUM`, legacy default QUORUM). Fixed quorum remains 1–20; ALL derives its count from the bounded eligible directory at submission.
- `POST /api/v1/expense-policies/preview`: `{context:{categoryId,departmentId,currency,total,submitterId},candidate?:{definition,replacesId,expectedVersion}}`. Returns readiness/code/message, selected policy/revision, original and executable definitions, policy matching reasons, planned stages, evaluated UTC date and submitter. A candidate has the preview-only ID `candidate`; it is never persisted by preview.
- `GET /api/v1/expenses/{id}/workflow-preview`: current route for an authorized editable expense. Submitted/approved/cancelled attempts use their saved evidence instead (409 for live preview).
- Expense configuration gains `submitters` for configurators; RunView gains nullable `routing` for new attempts. Existing Page/error envelopes remain unchanged.
- Existing policy publication/state and expense submission/decision endpoints retain expected-version and authorization contracts.

No financial amount columns or posted journals are changed. A verified encrypted local backup precedes the additive migration. Paid services, hosting and deployment remain unused.

## Verification — 2026-12-15

- Full backend suite: **117 tests, zero failures/errors/skips** on H2 with all twelve Liquibase changesets, Java 21 and cached Gradle 9.2.1. Six new routing integration journeys cover ANY/ALL and fixed-quorum compatibility, frozen assignments after policy revision, skipped-stage compaction, preview/submission equivalence, OR routing and boundaries, no-match/ties/self-exclusion, preview non-mutation, tenant/role/reference isolation, unsafe rules, unconditional-stage requirements and replacement-family simulation. Existing financial, form, OCR-contract and session regressions passed. The pinned wrapper remains unchanged.
- Frontend: `npm run build`, `npm run lint` and `node --test tests/*.test.mjs` pass; eight existing exact financial/rule/adoption/CSV tests remain green. Browser interactions verify visual behavior rather than tests that mirror component markup.
- The first H2 run failed at schema validation because Liquibase's generic LONGTEXT mapping became a CLOB. The un-applied migration was changed to the existing explicit SQL pattern; the full rerun passed. Local MySQL migration 012 then succeeded in 298 ms after a verified encrypted backup; Hibernate validation/startup passed. The full automated suite was not rerun against a separate MySQL test database.
- The long-running Vite process initially served a stale cached expense module despite a page reload. Restarted only the verified local frontend process, then verified the updated interface through normal navigation. Backend and frontend remain local.

### Live browser acceptance on MySQL

- Opened the builder from Expense settings; confirmed the old policy authoring form is replaced while categories/departments and form-builder access remain available.
- Created **Synthetic visual route 15**. A priority-100 candidate tied the existing default and could not publish. Changed to priority 10, tested stage reordering, ANY business review, conditional ALL finance review, and a high-value owner stage that is skipped for the 118.00 fixture.
- Added OR policy routing: total >100 OR Operations department. At total 50 with no department, preview selected the existing fallback. At total 50 with Operations it selected the candidate and skipped higher-total stages. At 118 with no department it selected the candidate and included finance. Fresh preview enabled explicit publication.
- Reopened the already-labelled synthetic claim **EXP-64848498**, explicitly adopted the current no-custom-form state, saved, previewed its real backend route and submitted attempt 2. Attempt 1 remained cancelled and unchanged.
- Published revision 2 with a finance threshold of 50,000 while attempt 2 was active. Signed in as the existing Demo Approver and Demo Finance test identities. Attempt 2 still required both revision-1 stages, advanced only after the assigned first vote, then completed **APPROVED** after finance's vote. Its original routing evidence, skipped stage, assignments and both comments remained visible. No journal or payment was created.
- Deactivated only the synthetic latest policy. Both synthetic family revisions are now inactive; the original **Demo two-stage expense review revision 2** remains active. The approved synthetic claim is intentionally retained as immutable unposted test history, not deleted or misreported as cancelled. Owner sign-in was restored.
- Checked 1440px desktop/dark and 390px mobile/light layouts, stage drawer scrolling, responsive conditions, stage movement, publication confirmations and nested stage/workflow discard guards. Mobile document width was 375px within a 390px viewport. Temporary viewport overrides were reset.

## Changed files

Backend: new `expenses/application/ApprovalRouting.java`, `WorkflowContracts.java`; extended `ExpenseContracts.java`, `ExpenseSettings.java`, `ExpenseService.java`, `ExpenseFieldRules.java`, `expenses/api/ExpenseController.java`, `expenses/domain/ApprovalRun.java`, and `tenant/application/ApproverDirectory.java`. Added migration `012-workflow-routing.yaml` and its master include; added `ApprovalRoutingIntegrationTests.java`.

Frontend: new `pages/ApprovalWorkflows.tsx`, `components/WorkflowDiagram.tsx`, `approvalWorkflowTypes.ts`, and shared `ExpenseConditionsEditor.tsx`; updated `pages/Expenses.tsx`, `pages/ExpenseForms.tsx`, `App.tsx` and shared `design-system.css`. Documentation: ADR 0010, this usage/API/verification report, README, roadmap, progress and dynamic-plan continuation. Earlier unrelated uncommitted changes were preserved.

## Remaining boundaries

This completes the visual ordered/conditional expense-routing and preview slice. Arbitrary cyclic graphs, branch/custom-answer routing, persisted authoring drafts, deadline/escalation automation, out-of-app delivery and deployment remain separate extensions. Existing delegation/reminders, rejection/resubmission, fixed voting, accounting integrity and authorization continue to use the established runtime. No money, paid service or hosting was used.


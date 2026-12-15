# Dynamic financial configuration — journal numbering and account mappings

## User workflow

Open **Journals & posting → Numbering & account mappings**. Owners/accountants can publish settings; viewers can inspect them. Existing privileged MFA and membership checks apply. Owners do not gain posting permission.

**Journal numbering:** choose an uppercase prefix (1–10 letters/digits/underscore/hyphen, starting with a letter), minimum width 1–12 and a reason. The UI shows an illustrative next number, then confirms publication of a new immutable revision using the expected current revision. The default remains JN- with six digits. One monotonic tenant counter covers expense journals and reversals. Changing formats never resets the counter, renames old journals or reserves previewed numbers. If a proposed allocation collides with a prior number, posting fails and the counter remains unchanged; choose a distinct format. There is no reset endpoint. A safe restore publishes the previous format as a new revision.

**Account mappings:** publish a rule with currency, optional category/department, inclusive accounting-date window, numeric priority, distinct cost/offset accounts and EXPENSE or RECOVERABLE tax treatment. Cost must be active EXPENSE/ASSET; offset active ASSET/LIABILITY; recoverable treatment requires an active recoverable tax code. Rule references are tenant-scoped and constrained in the database. Rules use immutable family revisions; revisions deactivate their predecessor, while explicit latest-revision state changes are audited. Up to 50 rules can be active. Equal lowest-priority matches block applying a rule; no match reports an actionable error. Manual mapping remains a deliberate alternative.

In **Prepare journal** or an editable journal, choose the accounting date and **Preview account mapping**, inspect the matched revision and actual account labels, then **Apply preview to draft**. Saving still creates/updates only a draft. Selected financial controls stay linked to that revision until **Switch to manual mapping** is chosen. Supplied financial fields must agree with the selected rule; forged mixed provenance fails. Required accountant review/posting, exact approved-source totals/tax, active accounts, open periods and balanced generated lines remain unchanged. A recoverable rate inconsistent with the source is rejected by the journal generator even if the rule's static references are valid.

## Historical integrity

The journal saves the full selected rule revision and, at posting, the number-format revision/counter/number. These appear in **Saved financial configuration** and journal history snapshots. Old journals without this metadata remain readable without invented configuration history. New config never changes a posted number, debit/credit line, source, approval run or posted time. Existing pinned drafts retain their rule snapshot even if its family is revised or deactivated; applying a different/current rule is explicit. Changing the accounting date must still fit the pinned rule window. Manual changes clear rule provenance explicitly. Reversals retain original mapping evidence, swap the original lines exactly and receive their own number-format evidence.

## Persistence and contracts

Migration **013-financial-configuration** adds `journal_numbering_revisions`, relational `account_mapping_rules`, and nullable `journals.mapping_rule_json` / `numbering_json`. Core accounts and amounts stay relational. The existing counter, unique journal-number constraint, posting/reversal state machine, locks and transaction boundaries are retained. No posted row is rewritten by migration.

New `/api/v1/financial-settings` endpoints:

- GET root: management capability, current numbering, last counter and unreserved next-number preview. Counters are decimal strings.
- GET `/numbering`: bounded paged immutable history. POST `{prefix,padding,expectedRevision,reason}` publishes a new format.
- GET `/mapping-rules`: bounded paged family history. POST `{definition,replacesId?,expectedVersion?,reason}` publishes a rule/revision. PATCH `/{id}` with `{active,version}` changes only latest-revision state.
- GET `/mapping-preview?expenseId=&accountingDate=`: authorized approved source and date; returns matched rule and proposed journal draft. It creates no record and allocates no number.

Journal draft commands optionally gain `mappingRuleId` / `mappingRuleVersion`. Omitting both keeps existing manual contracts. Journal views/history gain nullable `mappingRule` / `numbering` evidence. Normal API validation, 403 permissions, concealed 404 foreign IDs, 409 version/collision conflicts and 422 domain errors apply. Existing Page/error envelopes remain unchanged.

## Boundaries

This is the first financial configuration slice, consumed by real journal and reversal workflows. Invoice/credit-note/payment domains and numbering, annual resets, FX, per-line conditional rules and arbitrary posting expressions are not implemented. No new infrastructure, money movement, paid tool or deployment is used. 
## Verification — 2026-12-15

- **125 backend tests, zero failures/errors/skips**, Java 21, cached Gradle 9.2.1 `test` on H2 with all thirteen Liquibase changesets. Eight new integration journeys cover format/SQL date/input validation, rejection of reset properties, counter continuation, original-post preservation and reversal evidence, pinned mapping after a family revision, future rule selection, tenant/role/reference isolation, ties, closed periods, tax mismatch, explicit manual provenance, stale previews, concurrent number allocation/publication and collision rollback. The collision fixture advances a test-only counter to simulate intervening allocations; no application counter was reset or changed outside normal posting.
- Frontend `npm run build`, `npm run lint` and `node --test tests/*.test.mjs` pass cleanly; eight existing display/precision/rule/CSV tests remain green. Browser verification covers the new interactions rather than shallow markup tests.
- Verified an encrypted local database/object backup before migration. Migration 013 applied successfully to MySQL 8.0.44; Hibernate validation and backend startup/readiness passed. Automated tests used H2; the full suite was not rerun against an isolated MySQL test database in this increment.
- Existing local journals **JN-000001–JN-000004** were visible after migration. The counter remained 4 and initially previewed JN-000005, demonstrating no reinitialization. Published synthetic format SYN-/4 as numbering revision 1, which previewed SYN-0005 without reserving it.
- Published **Synthetic office mapping 15** revision 1 (debit 5000 / payable 2200, expensed tax). Through real approved-source selection, previewed the actual account labels, applied explicitly, and saved balanced draft **DRAFT-416144BB** for the clearly synthetic layout-fixture claim EXP-64848498. Then revised the current rule to use offset 1000 and deactivated that revision. The existing draft could still save/review using pinned revision 1 and its original payable account.
- Signed in as the existing independent Demo Finance test identity and posted **SYN-0005**, counter 5, numbering revision 1. The saved rule evidence still showed mapping revision 1 and the original offset. Restored default JN-/6 by publishing numbering revision 2, then prepared, reviewed and posted the exact full reversal **JN-000006**, counter 6, same accounting date 2026-12-14. Reversal evidence retains mapping revision 1 and its own numbering revision 2. The pair has zero net account effect; both postings/history remain immutable.
- Reloaded original **JN-000004** and compared its rendered line table with the captured pre-test version: identical. Existing posted numbers remained intact. The new synthetic journal/reversal are retained as explicit audit evidence; no deletion or renumbering was used.
- Final settings: JN-/6 at revision 2, last counter 6, next unreserved number **JN-000007**. Both synthetic mapping revisions are inactive. Owner sign-in was restored. No money movement, payment, deployment, hosting or paid tools were used.
- Inspected desktop 1440px/light and mobile 390px/dark settings/history/dialogs; mobile document measured 375px inside the 390px viewport. Checked nested mapping discard confirmation and numbering navigation guard. Temporary viewport overrides were reset. The browser session was refreshed after backend restart before testing the new screens.
- `git diff --check` passes (line-ending warnings only). No unresolved test failure remains.

## Changed files

Backend: new `postings/application/FinancialContracts.java`, `FinancialSettings.java`, `postings/api/FinancialController.java`, typed `postings/domain/NumberingRevision.java` and `AccountMappingRule.java`, their repository interfaces, and `FinancialConfigurationIntegrationTests.java`. Extended `JournalContracts.java`, `JournalService.java`, `domain/Journal.java` and `persistence/JournalRepository.java`; added migration 013 and its master include.

Frontend: new `pages/FinancialSettings.tsx`, `components/FinancialEvidence.tsx`; updated `pages/Journals.tsx` and `App.tsx` for configuration access, explicit mapping preview/application/manual mode and saved evidence. Documentation: ADR 0011, this report, README, roadmap, progress and dynamic-plan status. Existing unrelated uncommitted work was preserved.


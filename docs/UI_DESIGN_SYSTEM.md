# LedgerPilot UI design system

## Scope and status

This increment establishes shared interaction foundations and applies them across the implemented local application. It is **not completion of the entire expanded UX backlog**. See UI_UX_SCREEN_PLAN.md for the screen inventory and the remaining work below. No backend schema, authorization rule, accounting contract, hosting or paid dependency changes.

## Foundations

- Preserve the original LedgerPilot mark, forest/gold brand and editorial headings. Control/body typography uses the local system sans stack; no external font requests.
- Theme colors are semantic CSS variables in `src/index.css`: canvas, surface, surface-alt, text, muted, border, primary, accent, success, error and focus. `components/ui/design-system.css` adds spacing, control/panel radii, animation duration, navigation width and six theme-aware chart colors.
- Spacing scale: 4, 8, 12, 16, 24, 32 px. Controls have visible keyboard focus and at least 42 px height in workspaces; navigation targets are at least 44 px.
- Responsive shell: expanded/collapsed sidebar above 800 px; modal navigation drawer below. Reports become one column below 1000 px; narrow charts/forms adapt below 600/800 px. Financial tables scroll inside named keyboard-focusable regions.
- Only appearance preferences are stored locally. Receipt content, financial drafts, credentials and financial reports are not cached in localStorage.

## Reusable interactions

| Component | Contract and use |
| --- | --- |
| `Dialog` | Native modal focus containment, Escape, focus restoration, nested-modal stacking, background scroll lock; small/medium/large/fullscreen/drawer/split variants. Busy actions cannot dismiss through heading/Escape. Ledger forms, expense/journal decisions, access review, mobile navigation and original-image preview use it. Split body supports two panels and collapses on mobile. |
| `DetailTabs` | Roving tab focus, arrow/Home/End keys, selected state and labelled panel. Expense, journal and bank detail workspaces. |
| `DataTable` | Typed columns, required columns, visibility, page selection, export current page/selection, real pagination props, loading and empty states. Documents, expenses, journals, bank transactions, members and invitations use server pagination; account reporting pages the complete trial-balance response locally and says so. No bulk financial decisions. |
| `SearchSelect` | Explicit search input plus native labelled selector; keyboard/mobile native selection retained. Filters supplied options, preserves current selection, reports filtered count. Expense categories use it. It does not claim to search unloaded server pages. |
| `StatusBadge` | Shared text/dot status semantics for document, expense, journal and bank workspaces; themes use semantic success/error/pending/neutral tokens. |
| `useConfirmation` | Shared reviewed confirmation before bank mapping or approval-policy state changes. |
| `LoadingPanel` | Skeleton/status feedback for initial asynchronous workspace data. No fabricated processing percentages. |
| `useAsyncTask` | Synchronous submission lock, busy state and API error feedback for edited identity/settings forms. |
| `useUnsavedChanges` | Router navigation/back blocking plus native reload/close protection; accessible keep/discard dialog. Document review, expense/policy drafts, bank mapping/import/match preparation, journal drafts/details, organization and profile settings. Successful create explicitly permits navigation. Uses React Router's data router; existing URLs and auth boundary remain. |
| `money` / `csv` | Four-decimal BigInt parsing and ratios for drawing only; CSV quote escaping and spreadsheet formula neutralization. No float accounting math. |

## Workspaces

- Documents retain source/evidence beside reviewed fields on desktop and stack on mobile. Safe image originals can open in a full-screen viewer. PDF originals remain authenticated downloads; existing CSP prohibits embedded PDF frames.
- Upload transfer progress uses Axios loaded/total bytes only. Unknown totals are indeterminate. Transfer completion says server validation is pending; OCR uses real status polling, not a fake percentage.
- Expense creation separates details, allocations and final review. Existing draft edit/save and all backend version checks remain. Explicit saving is retained: automatic saving must not accidentally confirm a review or overwrite a concurrent draft.
- Expense details separate editable/details, approval attempts and immutable history. Journal details separate entry, approved evidence and history; balance remains visible. Action dialogs retain required comments and server eligibility controls.
- Bank workspace separates transactions, posted ledger lines, imports and match history. Duplicate acknowledgements, conflicts, immutable source rows and explicit reconciliation allocations remain intact.
- Financial activity uses `/ledger/trial-balance` for six individual calendar months and their full range. Line/area/stacked charts, debit allocation donut, account bars, exact-value table and monthly journal drill-downs all use actual posted data including reversals. Debit/credit movement is explicitly not labelled profit, spending or cash flow. No cross-currency addition.
- Banking and reporting route bundles load on demand. Production build has no oversized-chunk warning.

## Local verification (14 December 2026)

- `npm run build`: passed. `npm run lint`: passed without warnings after final fixes.
- `node --experimental-strip-types --test tests/ui-financial.test.mjs`: four tests pass (exact high-value decimals, invalid precision, empty/large chart ratios, CSV formula/quote safety).
- Browser at desktop 1440×1000 and mobile 390×844; initial narrow viewport also audited. Light/dark themes, sidebar collapse, mobile navigation open/close/route selection, modal Escape and tab keyboard navigation verified.
- Financial report: LKR 472.00 debit/credit, balanced; monthly values and account allocation came from the real local posted entries. December drill-down selected POSTED and December accounting dates. Selected-journal CSV downloaded to the normal Downloads folder.
- Document source preview compared against synthetic receipt, then review saved and three-step expense draft created end to end. Synthetic verification draft `EXP-1E2E8908` remains **DRAFT**, labelled “UI verification draft - synthetic receipt - do not submit”. No new approval, journal posting, reconciliation, payment or permission change was made.
- Report ending November returned actual zeros and an empty chart state; restoring December returned the posted totals. Column hide and Escape dismissal verified. Policy wizard final review/discard and bank deactivation cancellation verified without changing configuration.
- Existing-source conflict correctly prevented duplicate expense creation and preserved wizard inputs. Unsaved leave dialog's keep/discard paths verified.
- Existing expense approval history, posted journal evidence/history, bank ledger and import tabs, conflicting-ID blocked commit, matching view and saved reconciliation history inspected. Member role change dialog opened and cancelled; no access changed.
- Organization/profile/workflow settings and public registration/recovery/verification/invitation/session-expired/denied states inspected. Password/MFA changes and outgoing invitations were not executed as UI tests.

## Remaining UX work / honest boundaries

- Server-side sorting is now implemented for all 11 operational list endpoints, with filename search for documents. Current-page exports remain explicitly scoped. See UI_SORTING_OCR_REFINEMENTS.md for keys and tests.
- Ledger setup, trial balance, statement imports, posted bank lines and duplicate previews now use DataTable. Bounded financial line/summary/history displays retain their specialized semantic layouts. Expense, journal and bank list tabs use the shared keyboard contract.
- Policy publishing now uses conditions/stages/final review with unsaved protection; the wizard was reviewed and discarded without publishing. Bank matching now has searchable allocation selectors, an exact entered-total preview and explicit discard confirmation before capacity refresh. Those accountant-only additions were checked by build/lint and component reuse; a new confirmed reconciliation was deliberately not executed during this UI increment. Additional per-pair capacity previews and automated interaction coverage remain follow-up refinements.
- Automatic draft saving, in-product draft resume, persisted column preferences, comprehensive screen-reader auditing and automated browser regression remain follow-up increments. This verification is not a WCAG certification or a test of every possible financial transition.
- Vendor management, invoice lifecycle, budgets/utilization and expanded statutory financial statements lack domain APIs. They remain real backend prerequisites; no sample metrics or fake utilization have been added.
- Final browser reload found no captured console errors, no open leftover dialog, and restored body scrolling after drawer navigation. The default 319 px browser surface exposed a 1 px body minimum-width overflow; the narrow-screen minimum was corrected.
- Existing local launch/security findings remain separate and unresolved unless their own evidence says otherwise. Nothing here authorizes deployment.

## Modified files and contract summary

- `ledgerpilot-frontend/src/App.tsx`: responsive shell, route focus, data router and reports/lazy routes.
- `ledgerpilot-frontend/src/components/ui/`: shared dialog, tabs, table, status, loading, search selection, submission/confirmation/unsaved hooks, financial display/export helpers and design-system stylesheet.
- `ledgerpilot-frontend/src/pages/{Documents,Expenses,Journals,Banking,LedgerSetup,pages}.tsx`: module migrations and form feedback. `Reports.tsx` adds real-data financial activity.
- `ledgerpilot-frontend/tests/ui-financial.test.mjs`: financial display and CSV safety checks.
- `docs/UI_UX_SCREEN_PLAN.md`, `docs/UI_DESIGN_SYSTEM.md`, `docs/ROADMAP.md`: screen audit, implementation evidence and open backlog.
- New frontend route: `/app/reports`. Journal deep links accept `fromDate`/`toDate` and initialize a posted-only filter. That first increment left backend HTTP contracts unchanged. The subsequent optional sorting, filename-search and re-extraction extensions are documented in UI_SORTING_OCR_REFINEMENTS.md; migrations and financial permissions remain unchanged.

Account/workspace settings correction: shared settings primitives, responsive workspace gateway, tabbed account/security/session workspace and organization preferences are documented with browser verification in [UI_SETTINGS_CORRECTION.md](UI_SETTINGS_CORRECTION.md).

The remaining implemented route families use the shared PageHeader and operational density rules. See [UI_REMAINING_PAGES.md](UI_REMAINING_PAGES.md) for desktop/mobile inspection, interactions, verification and limits. Shared ThemeToggle instances observe the root theme attribute so sidebar/drawer labels remain accurate.

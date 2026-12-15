# Dynamic SaaS gap analysis and delivery plan

## Assessment — 2026-12-15

Inspected routes, module services/controllers/repositories, role permissions and migrations 001–008. Existing capabilities: organizations/memberships; strongly typed chart/period/tax data; expense categories and departments; conditional versioned sequential/parallel approval policies with immutable submission snapshots, delegation and reminders; document OCR/review; balanced journals/posting/reversals; bank imports/reconciliation; real posted-activity reports; shared settings/dialog/table components.

Gaps: business dimensions and non-financial reference catalogs have no centralized administration; configuration inheritance and draft/publish foundation are absent; custom forms and general controlled business rules are absent; workflow preview/deadlines/escalation and visual builder remain partial; numbering is fixed; dashboard layouts/saved report configurations/template management are absent. Vendor/customer invoice lifecycle, budgets, statutory reporting and revenue/cash-flow classifications require domain implementation before truthful widgets/reports can exist.

## Incremental execution

1. Assessment/ADR and additive core master-data slice: branches, cost centers, projects, payment terms and document types. Preserve existing accounting/category/department/bank entities; link to their existing screens. Immutable system document-type defaults with tenant overrides, explicit same-tenant branch relationships, effective dates, code uniqueness, optimistic updates, audit/history, bounded atomic imports and server-paginated CRUD. No arbitrary master JSON and no financial transactions converted into catalog records.
2. Versioned configuration: typed registered keys, draft/publish/revert-as-new-revision, effective dates and explicit allowed scopes. System → organization → branch; user preference only for presentation keys. Snapshot consumed policy versions. No UI to edit security roles or accounting invariants as ordinary config.
3. Forms/rules: controlled typed metadata and AND/OR comparison AST, bounded evaluation, preview/explanation, immutable definitions, relational financial fields retained. Integrate first with expense drafts/submission, then supported domains.
4. Approval extensions: reuse saved policies and existing engine; add visual stage editing, preview, supported deadlines/escalation without changing existing runs.
5. Financial configuration: validated numbering/account mapping and immutable transaction snapshots; no retrospective changes or closed-period bypass.
6. User experience/reports: backend-persisted preferences and authorized data, saved views/global search. Statements only after validated statement domain contracts exist.
7. Notification/template automation with local/in-app delivery first; paid delivery and deployment remain deferred.
8. Advisory local AI suggestions followed by cross-tenant, historical, concurrency, end-to-end and accessibility/performance checks.

This document is a phased plan, not a claim that all ten requested phases are complete. Each phase must record implementation and verification separately.

## Delivered increment — 2026-12-15

Assessment and the first master-data slice are implemented; the versioned configuration foundation now has one connected presentation setting. See [master-data contracts](MASTER_DATA_CATALOG.md), [configuration contracts](VERSIONED_CONFIGURATION.md) and [verification/file inventory](DYNAMIC_FOUNDATION_VERIFICATION.md). This is incremental completion of the foundations, not completion of all ten phases. Further master domains should be introduced alongside actual consuming workflows, rather than empty speculative catalogs.

## Expense forms/rules continuation — 2026-12-15

The first dynamic form/rule consumer is implemented end to end: configurable expense fields, bounded ALL/ANY conditions over category/department/currency/reviewed total, backend preview and conditional submission validation. Immutable form revisions and explicit adoption protect historic/in-flight evidence. See [contracts and verification](EXPENSE_DYNAMIC_FIELDS.md). Broader rule actions, branch/custom-answer dependencies and other domain forms remain future scope; this does not complete every Phase 4/5 feature in the original prompt.

## Visual workflow/routing continuation — 2026-12-15

Implemented the visual ordered-stage editor, policy/stage conditions, ANY/ALL/fixed quorums, hypothetical and saved-draft backend previews, and immutable per-attempt routing evidence. The old policy editor is replaced to prevent hidden conditional settings. See [usage and acceptance evidence](VISUAL_APPROVAL_WORKFLOWS.md). Branch/custom-answer routing and deadline/escalation automation remain future scope; existing delegation and in-app reminders are reused.

## Financial configuration continuation — 2026-12-15

Implemented actual journal/reversal numbering formats with the existing monotonic sequence, typed account-mapping family revisions, approved-source mapping previews, explicit application/manual overrides and immutable per-journal mapping/number evidence. Existing postings were not rewritten; a synthetic posting/reversal verified the new behavior. See [financial configuration](FINANCIAL_CONFIGURATION.md). Invoice/payment numbering, resets, FX and other financial domains remain future work.

## Personal dashboards/reports continuation — 2026-12-15

The posted-activity slice now persists private dashboard layouts and named report definitions with typed widget/date/style configuration, exact consistent backend snapshots, CSV and journal drill-downs. Existing JOURNAL_READ and historical financial content are preserved. See [contracts and evidence](CUSTOM_DASHBOARDS_SAVED_REPORTS.md), ADR0012. Shared dashboards, global search, statement domain contracts and scheduled reports remain future increments.

## Local notification automation continuation — 2026-12-15

The first template/automation consumer is implemented for existing expense events and private in-app delivery: immutable templates, bounded conditions, authorized real-expense previews, deduplicated outcomes and unchanged workflow-owned recipients. Existing approval snapshots, reminder cadence and posted financial history are preserved. See [implementation and evidence](LOCAL_NOTIFICATION_AUTOMATION.md), ADR0013. Cross-domain actions, scheduled external delivery and other remaining programme phases stay separate.

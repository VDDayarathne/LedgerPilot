# Versioned configuration — presentation foundation

The first registered setting is `MASTER_PAGE_SIZE`, consumed by the master-data workspace on entry. Allowed values are 10, 15, 25, 50 and 100. This focused slice proves persisted configuration, publication and resolution using an actual consumer. It does not claim a universal configuration engine or change financial behavior.

## Scope and lifecycle

System default (15) → organization override → current user's preference. All active members can manage their own presentation preferences; only owner/admin can manage or inspect organization revision history. Administrators cannot inspect or mutate other users' preferences. There is no platform/system mutation endpoint. Branch scope is intentionally unregistered until a branch-aware consumer exists. Financial and security keys cannot be inserted by clients and must never inherit user presentation preferences.

Save creates an immutable draft with a reason and monotonically increasing revision number within tenant/key/scope/owner. Preview validates without persisting. Publish revalidates and uses an expected entity version; concurrent transitions have one winner. Published content is immutable. Copying any version creates a new draft, so restoration is explicit and auditable. An older draft cannot publish over a newer publication. Deactivation retains the published content and audit record. There is no destructive delete or in-place published-content update.

Effective dates are UTC calendar days, inclusive. Resolution selects the highest published revision whose start day has arrived at each scope. A retired or expired latest applicable revision inherits the parent scope, rather than reviving an older override. A future publication does not replace today's applicable setting. Backdating does not reconstruct historical resolutions; consumed financial policy snapshots are required before this foundation can govern transactions. The current setting is presentation-only, and no historical financial records depend on it.

## Contracts

`/api/v1/configuration`: GET `/catalog`, GET `/resolved`, GET `?key=&scope=&page=&size=`, POST `/preview`, POST to create a draft, POST `/{id}/publish` and `/{id}/deactivate` with `{ "version": number }`. Paged history is bounded to 100 rows. Unknown keys/scopes and invalid choices/dates fail validation. Foreign IDs and other users' personal revisions return 404. Organization management without permission returns 403. Stale versions, repeated transitions and superseded drafts return 409.

Migration 010 adds relational `configuration_revisions`, tenant/key/scope/owner uniqueness and resolution indexes, actor/tenant relationships, date/state constraints and optimistic entity versions. Tenant locking serializes revision allocation and transitions. Audit events commit in the same transaction. There is no new cache to invalidate; values resolve on workspace entry and configuration publication refreshes its own screen.

The UI uses shared settings sections, tables, dialogs, alerts, busy controls and unsaved-change guards. It shows the effective source, before-publication context, saved history, UTC dates, change reasons, preview feedback and explicit confirmations. Organization scope is absent for unauthorized users. Draft save and publication are distinct actions.

## Remaining phases

The presentation foundation remains limited to its registered setting. The subsequent [expense custom-fields slice](EXPENSE_DYNAMIC_FIELDS.md) now implements versioned forms and bounded conditional validation in the expenses capability. The subsequent [visual workflow editor](VISUAL_APPROVAL_WORKFLOWS.md) adds conditional expense routing and previews. Branch policy inheritance, general cross-domain business rules, numbering/account-mapping configuration, saved dashboards/reports, notification/template publishing and additional advisory AI remain open. Existing validated accounting, approvals and OCR continue to own their established behavior. See the [incremental plan](DYNAMIC_CONFIGURATION_ENGINE.md).

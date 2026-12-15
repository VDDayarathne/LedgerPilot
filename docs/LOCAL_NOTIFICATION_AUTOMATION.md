# Configurable local notifications and automation

Implemented locally, 2026-12-15. Open **Expense settings → Configure notifications & automation**. Recipients continue to use **Expenses & approvals → Notifications**.

## Supported workflow

Owners/accountants can configure six existing event types: approval assignment, delegation, expense approval, rejection, request for changes and due approval reminders. Each event has an enabled flag, plain-text template and optional ALL/ANY delivery conditions over category, department, currency and exact reviewed total. These conditions control only message delivery. They never change the expense status, approval route, required votes, accounting mappings, posting or payments.

Supported placeholders are `{{expenseReference}}`, `{{merchant}}`, `{{currency}}`, `{{total}}`, `{{status}}`. Values come from the tenant-scoped expense; totals use exact currency-scale decimal formatting. Bodies are limited to 400 characters before substitution and validated against a conservative 1,000-character rendered maximum. Unknown variables, malformed braces, HTML, expressions, control characters and excessive expansion are rejected. Rendered source values are plain text in the UI; no dynamic HTML or external destination is evaluated.

Select an event, edit its template/conditions, preview with an existing authorized expense and publish with a reason. The search uses the existing merchant/description endpoint, returns at most 50 matches and can narrow the list. Preview shows the real rendered values, enabled/matching result and workflow-owned recipient rule; it sends nothing. A preview of a historical/cancelled expense does not imply that an event will be emitted for that expense. Actual delivery still requires the real workflow trigger and a currently eligible recipient.

Publications append immutable revisions. An expected revision prevents stale/concurrent replacement. Historical templates can be loaded into the editor and explicitly published as a new revision; **Use system default** also requires a new publication to take effect. Loading or editing a template never rewrites already delivered messages. Event switching and route changes warn about unsaved template/reason changes. Saving/previewing buttons prevent duplicate requests and provide busy/error/success feedback.

## Permissions and delivery semantics

- Settings, preview, publication, revision history and automation activity require existing EXPENSE_CONFIGURE authority: OWNER or ACCOUNTANT. ADMIN, APPROVER, EMPLOYEE and VIEWER remain denied. No role/permission grants were added.
- Notification reads and acknowledgements require EXPENSE_READ and ownership of that inbox item. Current access to its associated expense is checked again. Role downgrades that remove all-expense access hide earlier messages for other submitters, including from unread counts. Removed/suspended memberships remain denied.
- Recipients come from the actual approval task or expense submitter. Configuration cannot supply recipient IDs, change assignments or send a manual message. Active membership and expense-read authority are rechecked before rendering/delivery. Assignment/delegation/reminder recipients must also retain approval authority; reminder processing additionally checks the task's required role and excludes the submitter.
- Dispatch, notification and source transition share one local database transaction. A unique tenant/event-source dedupe key prevents replay. Outcomes are DELIVERED, DISABLED, CONDITION_NOT_MET or RECIPIENT_INELIGIBLE. Suppression does not fail or approve the business action, and later template changes do not replay suppressed past events.
- The final message and template ID are captured on each new notification. Legacy messages remain unchanged with nullable provenance; their existing read contract remains available. Notifications are advisory evidence about an event, not proof of current task status: a subsequently withdrawn claim can still have its original assignment message.
- Reminder cadence/max attempts remain pinned to the approval policy captured at submission. The existing local scheduler scans at most 50 due tasks; each now commits separately with tenant-first/task-second locking. Active run, current stage, pending status and eligible assignee are rechecked. Disabled/mismatching reminders consume one bounded policy opportunity, preventing a later burst. Inactive tenants/recipients are deferred without sending; cancelled/finished attempts stop reminders. No new scheduler, external task, email, SMS, push service, webhook or paid tool is created.

## Persistence and API changes

Liquibase **015-notification-automation** adds notification_templates and notification_dispatches with tenant-leading uniqueness/indexes and same-tenant source/template foreign keys. It expands expense_notifications.message from 160 to 1,000 characters and adds nullable event_type/template_revision_id. Earlier migrations and stored financial/history/message content are preserved. An encrypted local backup was taken with the backend stopped before migration. The migration and Hibernate validation passed on the populated local MySQL 8.0.44 database.

All new endpoints use `/api/v1/notification-settings`, the existing tenant context and error/Page conventions:

| Method/path | Contract |
| --- | --- |
| GET `/` | Six supported events, recipient explanations, system defaults and latest tenant revision |
| POST `/templates` | `{definition:{event,enabled,body,conditions},expectedRevision,reason}`; returns created immutable revision with Location; stale expected revision409 |
| GET `/templates?event=…&page=0&size=20` | Tenant-scoped immutable history for one supported event; size1–100 |
| POST `/preview` | `{definition,expenseId}`; real-expense rendered message, enabled/condition booleans, recipient explanation; cross-tenant expense404; no notification/dispatch |
| GET `/deliveries?page=0&size=20` | Tenant-scoped dispatch outcomes with expense, recipient display name, template revision/evidence and time; size1–100 |

The existing GET `/expense-notifications` and POST `/expense-notifications/{id}/read` routes remain. NotificationView adds nullable eventType and templateRevisionId; old fields are unchanged. Both inbox and unread-count queries now enforce current expense visibility as well as tenant/recipient scope. Read acknowledgement is idempotent and serialized under the tenant lock.

The new internal `TenantService.lockForBackgroundOperation` application port allows the local reminder worker to acquire the same tenant lock and check active status without importing another module's repository. It is not an HTTP endpoint and requires an existing transaction. See ADR0013.

## Verification

### Automated checks

- `./scripts/backup-local.ps1`: encrypted local backup completed before migration.
- Java21, cached Gradle9.2.1 (pinned wrapper9.7.1 unchanged): `test` — **136 tests, zero failures/errors/skips**, on H2 in MySQL mode. Seven new NotificationAutomationIntegrationTests cover exact-value real-expense preview, no preview side effects, delivered revision/message immutability, system defaults, conditional/disabled dispatches without changing approval authority, no retroactive replay, tenant/category/role isolation, invalid variables/HTML/expressions/expansion/recipient override, optimistic conflicts, reminder bounds/cancellation, downgraded-member inbox/count/read restrictions, concurrent template publications and concurrent reminder deduplication. The 129 earlier regression tests pass.
- An intermediate failure came from reusing an outdated membership version in a test fixture; the fixture now uses the saved entity. Final suite is clean.
- Frontend `npm run build`, `npm run lint`, `node --test tests/*.test.mjs`: clean build/lint and **eight passing tests** for existing exact-money/rule/CSV primitives. No new dependencies.
- Full automated tests were not rerun on an isolated MySQL test database; the populated MySQL migration and actual browser/API flows below were verified separately.

### Browser acceptance on local MySQL

- Entered through Expense settings. Published assignment revision1 using real-expense values and an exact total condition. Preview of LKR118.00 suppressed at118.01 and permitted at118.00; no preview message was sent.
- Created a separate synthetic source `notification-acceptance.png`, processed it with the free local OCR service, compared the original and confirmed the review. The new expense is **EXP-AFAD2D98**, ID `afad2d98-1d1d-46f6-929d-eacae17337a3`, source `7f17bae0-2bde-45a2-b731-c34746369c50`, subtotal100.00/tax18.00/totalLKR118.00. Existing verification drafts were left unchanged.
- Submitted the synthetic claim through the normal two-stage route. Demo Approver received `Review EXP-AFAD2D98: LedgerPilot Notification Fixture — LKR 118.00. Status: SUBMITTED.` in its private inbox. Mark as read changed Read status and unread count6→5. The same approver was denied template settings by the backend.
- Owner automation activity shows ASSIGNED / delivered / Demo Approver / Revision1. Withdrew the synthetic claim; its attempt/history are preserved and final expense status is CANCELLED. No approval vote, journal, posting or payment was created by browser acceptance.
- Restored the original enabled assignment message with no conditions as **revision2**, preserving revision1 and its delivered message. Other events remain on system defaults.
- Mobile validation rejects `{{password}}`. Unsaved event switching opens a discard dialog. Loading revision1 restores its body/conditions to the editor while the current published revision remains2; discarded that editor draft without publishing.
- Desktop1440×900 and mobile390×844 layouts inspected in light/dark themes. The mobile document width375 fits390; event tabs and data tables use their contained horizontal scrolling. Temporary viewport override reset and original light theme restored. Final freshly loaded page reported no warning/error logs.
- Posted financial dashboard still shows balanced debit/credit movements **LKR708.00 / 708.00** and the same account balances. Existing approval attempts/policies, posted journals and numbering were not rewritten. Backend readiness remains UP.

## Changed files

- Backend expenses application: NotificationContracts.java, NotificationAutomation.java, ReminderDelivery.java (new), ApprovalReminders.java, ExpenseService.java, ExpenseContracts.java.
- Backend expenses API: NotificationSettingsController.java (new).
- Backend expenses domain: NotificationTemplate.java, NotificationDispatch.java (new), ExpenseNotification.java.
- Backend expenses persistence: NotificationTemplateRepository.java, NotificationDispatchRepository.java (new), NotificationRepository.java.
- Backend tenant application: TenantService.java (background lock port).
- Backend migration: db/changelog/changes/015-notification-automation.yaml (new), db.changelog-master.yaml.
- Backend tests: NotificationAutomationIntegrationTests.java (new).
- Frontend: src/pages/NotificationSettings.tsx (new), src/pages/Expenses.tsx (entry links/read busy state), src/App.tsx (route), src/components/ui/design-system.css (responsive editor/message styles).
- Docs: this report, ADR0013, README, ROADMAP, DYNAMIC_CONFIGURATION_ENGINE, IMPLEMENTATION_PROGRESS.
- Local-only synthetic invoice image remains under ignored ops-artifacts; encrypted source and application evidence remain local.

## Remaining scope

This is the local expense-event notification slice. Cross-domain triggers, arbitrary delayed actions/cron schedules, manual broadcasts, organization-wide recipient rules, translated templates, external delivery, durable remote-channel retries and notification retention policies remain separate work. Reminder timing is configured in approval policies, not retroactively changed by notification templates. There is no automation that approves, posts, pays or mutates financial values. Production load/security/accessibility gates, paid hosting and deployment remain deferred. No money was spent.

# ADR 0003: Reviewed-source expenses and versioned approval workflows

Status: Accepted. Date: 2026-12-14.

## Decision

Implement the expense and approval aggregate as a cohesive `expenses` capability in the modular monolith. It owns categories/departments, expense drafts and bounded line allocations, versioned policies, submission runs, assignment slots, append-only votes/history, and in-app notifications. Use application ports for reviewed document snapshots, ledger-account validation, and the tenant approver directory; never reach into their repositories.

Move the unchanged exact `Money` value object to `common.domain` as a shared primitive for documents, expenses, and accounting. Cross-module business data continues to use application ports; this avoids importing the accounting module's internal domain for shared arithmetic.

Financial source fields come from the immutable reviewed document. Expense line net/tax totals must match it exactly with currency-aware BigDecimal arithmetic. One expense per source document is enforced in MySQL. Separate uploaded copies with the same content hash cannot both be submitted/approved concurrently. Draft edits are version checked and recorded; submitted and approved content cannot be edited. Withdrawal/cancellation, rejection, or requests for information retain prior snapshots and decisions. Resubmission creates a new run using the then-current matching policy; approvals never carry forward.

Policies are immutable versions with an explicit currency, inclusive minimum/exclusive maximum, optional category/department and UTC submission-date conditions, priority, sequential stages, and a required vote count for each stage. A stage resolves either a role group or explicit approvers into frozen assignment slots; all slots at that stage act in parallel. Lowest priority number wins; a tie is an error. No matching policy or insufficient eligible non-submitter approvers blocks submission. There are no hardcoded financial thresholds or automatic/self-approval exceptions.

Delegation is an explicit policy option. The original assignee may delegate a pending slot or revoke that delegation, with history and comments. Delegates must be active authorized tenant approvers, never the submitter, and cannot occupy another slot in the same stage or vote twice. Role-targeted stages retain their role requirement on delegation. Current membership and permissions are checked again for each vote. Any rejection or request for information ends that attempt; reaching quorum advances to the next stage or approves the expense.

OWNER/ACCOUNTANT manage setup/policies and can approve assigned claims. APPROVER can approve assigned claims. EMPLOYEE can create/manage own claims. VIEWER reads tenant claims. ADMIN gets no implicit financial access. Even an owner cannot edit another person's draft or approve their own submission. Approval does not post accounting entries or authorize payment.

All commands acquire the existing tenant configuration lock before locking the expense/run/tasks, with READ_COMMITTED transactions and optimistic versions. This favors correctness at local/MVP volume. Immutable run snapshots preserve policy and financial evidence across later configuration changes. In-app notifications and bounded scheduled reminders require no paid delivery service. No new dependencies, infrastructure, deployment, or external messaging is introduced.

## Alternatives and boundaries

An external workflow engine or broker is unnecessary for the present transactional scope. Changing an existing policy in place would make historical decisions unverifiable. Browser-only thresholds and trusting expense totals from the client would violate authoritative financial validation. Line allocations are validated bounded JSON value objects inside the versioned expense aggregate; reports use indexed relational totals/dimensions. Full tax/FX, recurring expenses, posting/reversals, budgets, and AP/AR remain separate releases. Production scalability and notification delivery need later evaluation.

## Migration

Append-only changeset 004 adds tenant-owned expense/configuration/workflow/history/notification tables and composite foreign keys. No existing data or migration is deleted. Roll back behavior by disabling the feature while preserving records, or correct forward with a new migration.

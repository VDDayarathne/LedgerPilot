# ADR 0010 — Shared approval planner and immutable route evidence

Accepted for local implementation, 2026-12-15.

Extend the existing expense approval engine rather than introducing a second workflow runtime. Policy and stage definitions accept the same bounded ALL/ANY comparison groups as custom expense fields (category, department, currency, exact reviewed total). Existing currency/minimum/maximum/category/department/date filters remain mandatory AND filters. Conditional stages are omitted from the execution path when their group does not match; included stages retain their order and receive contiguous execution numbers.

Any-one, all-assigned and fixed-quorum voting are explicit modes. Legacy definitions default to fixed quorum and retain their historical required-vote behavior. All-assigned computes its required count from eligible assignees after submitter exclusion at submission, then freezes that count and group. A policy must retain an unconditional stage, no empty route auto-approves, and unavailable quorum blocks submission. Permission/membership and one-vote-per-person checks continue at decision time.

One ApprovalRouting planner serves hypothetical configuration previews, authorized saved-draft previews and actual tenant-locked submission. It explains policy matches, priority ties, included/skipped source stages, compact execution stages, assignees and quorum. Preview is advisory and mutates nothing. Submission recomputes against saved reviewed-source facts and current memberships under the existing tenant lock.

Add nullable routing_json to approval_runs (migration 012). New attempts freeze original definition, evaluated matches, stage conditions, execution path and assignment evidence, alongside the existing policy/expense/task snapshots. Existing attempts remain untouched and read through the existing snapshot path when routing_json is null. Publication, activation, later conditions, role changes and revised policy stages never rewrite historical routes or assignments. Policy revisions remain immutable family revisions with explicit expected versions.

Use one visual authoring workspace with keyboard-accessible stage movement and a shared condition editor. Remove the old policy authoring form so conditional settings are never hidden during revisions. Keep classification CRUD and form configuration in their existing screens. No arbitrary graph cycles, scripts, SQL, new infrastructure, payment initiation or deployment.

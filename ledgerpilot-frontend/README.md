# LedgerPilot frontend

React 19, TypeScript, Vite 8 client for LedgerPilot Phase 1.

The client now also includes Phase 2 ledger setup at `/app/ledger`, a live setup overview, an original LedgerPilot SVG identity, responsive tables/forms, and persisted light/dark themes. The financial backend remains authoritative. Account/period/tax definitions do not represent posted transactions. Shared styles are consolidated in `src/index.css`.

```powershell
npm.cmd install
npm.cmd run dev
```

The development server proxies `/api` to `http://localhost:8080`, so the default `VITE_API_URL=/api/v1` avoids cross-origin browser requests locally. Use an absolute HTTPS API URL only when the applications are intentionally deployed on separate origins; that origin must also be listed in the backend's `FRONTEND_ORIGIN` setting. The browser keeps access tokens only in memory; refresh credentials remain in backend-issued `HttpOnly` cookies. The client coordinates concurrent refresh attempts, retries a failed API call at most once, restores sessions on reload, and clears tenant state when selecting another organization.

Checks:

```powershell
npm.cmd run lint
npm.cmd run build
```
Expense management is available at `/app/expenses`, with reviewed-source creation, draft allocations, ordered/parallel approvals, preserved attempts/history, and private notification inboxes. Owners/accountants configure categories, departments, and versioned conditional policies at `/app/expense-settings`. The backend supplies role/action flags and validates financial values and workflow commands. See [Phase 4](../docs/PHASE_4_EXPENSES_APPROVALS.md). All money remains string-valued; the web client never authorizes financial decisions by itself.
Phase 5 journal screens are `/app/journals`, `/app/journals/new` and `/app/journals/{id}`. Owners/accountants prepare explicit account/tax mappings from approved sources; only eligible accountants see posting controls. Review, rejection, reopen, full reversal, replacement, source/history, posted trial balance and CSV controls consume authoritative backend commands. See [the Phase 5 report](../docs/PHASE_5_JOURNALS_POSTING.md).

Phase 6 starts at `/app/banking`: virtual bank setup and per-bank transaction, posted-line, statement-import and match-history tabs. Import previews show exact/possible/conflicting duplicates before explicit commit; possible duplicates require individual acknowledgement. Accountant allocation review supports partial/multi-item matches and reasoned unmatching with saved history. Amounts remain decimal strings and server-validated. Original-source download, movement totals and CSV export preserve traceability. See [Phase 6](../docs/PHASE_6_BANK_RECONCILIATION.md). Canonical UTF-8 CSV only; no bank feed or payment integration.

Phase 7 adds authenticator enrollment/one-time recovery display at Profile & security and second-factor fields for sign-in/password recovery/change. Invalid factor proofs are not automatically retried as expired sessions. Production-build preview (`npm run preview`) binds loopback and applies CSP/referrer/framing/feature headers; theme initialization is a local static script. Preview remains a local test tool. A future production static server must reproduce these headers, TLS and SPA routing. Dependency audit fixes are retained in the lockfile. See [Phase 7](../docs/PHASE_7_LOCAL_READINESS.md).

For authenticated preview testing only, start the dev backend in a shell with `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173,http://127.0.0.1:5173,http://127.0.0.1:4173`. Keep the normal 5173 origins; remove this process override and restart the backend after testing. The Phase 7 check restored the ordinary allowlist and stopped the temporary 4173 preview/8081 clone. No production CORS setting is widened.

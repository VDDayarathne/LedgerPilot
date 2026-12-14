# Windows local setup

Work in a writable folder containing the materialized `assets/ledgerpilot` tree. Python scripts here use only the standard library; application dependencies are installed separately. No container or cloud account is needed.

1. Check prerequisites with the packaged `scripts/preflight.py`. Java must be 21; Node must satisfy the bundled Vite version (Node 20.19+ or 22.12+; use a supported current release). Use Python 3.11/3.12 for the OCR environment. Install only missing prerequisites from official vendors or trusted registries; do not disable antivirus, change execution policy globally, expose MySQL, purchase subscriptions or install paid products.
2. With the buyer's local MySQL administrator, create a **new, empty** `ledgerpilot` database and a schema-scoped application user. Bind classic and X listeners to loopback. Do not use a shared/production database or grant global administrator privileges to the application. If database/OS administration is unavailable, report the blocker instead of weakening isolation.
3. Copy `ledgerpilot-backend/.env.example` to `ledgerpilot-backend/.env` only if no private configuration exists. Configure the buyer's DB URL, port, user and password. Generate independent random JWT and OCR shared secrets (at least 32 random bytes), and a base64-encoded 32-byte document storage key. Keep them private; do not print or transmit them. Preserve the storage key securely with backups. Defaults containing `replace-with` cannot run the app. Configure `PDFTOPPM_PATH` or `DOCUMENT_SCANNER_PATH` if needed.
4. Create the OCR virtual environment and install the pinned packages:

```powershell
python -m venv ledgerpilot-ai-service/.venv
ledgerpilot-ai-service/.venv/Scripts/python.exe -m pip install -r ledgerpilot-ai-service/requirements.lock.txt
```

5. Start OCR, backend and frontend in separate terminals using the commands in SKILL.md. Frontend startup runs `npm ci` when dependencies are missing. Backend startup uses the bundled Gradle wrapper; it may download its pinned distribution. If unavailable, do not silently change versions. `-UseCachedGradle` supports the documented Gradle 9.2.1 fallback only when already cached. Java dependencies are resolved from the build's configured repositories.
6. Check `http://127.0.0.1:8080/actuator/health`, `http://127.0.0.1:8000/health` and the UI at `http://127.0.0.1:5173`. OCR fails closed if scanning or PDF rendering is unavailable. Do not bypass that gate.
7. Register the buyer's own local identity in the UI. The `dev` profile uses a local test mailbox at `/api/v1/dev/mailbox?email=...`; inspect only the buyer's address, use its verification link locally and do not share tokens. Create their own organization. This package supplies no login or seeded records. Configure the chart of accounts, accounting periods, categories and approval policies before processing real expenses. Use synthetic data for initial checks.

For verification, run frontend `npm run build` and `npm run lint`, backend Gradle `test` (H2 tests; no real data), and the OCR `python -m pytest tests -q` inside its environment. Tests use synthetic fixtures. The bundled technical documentation describes the existing local security and production gates; passing these checks is not deployment approval.

Stop only processes started for this workflow, using their terminal interrupt or known process handle. Do not kill other applications merely because they use a desired port. There is no automatic database creation, background persistence, purchase, backup upload or deployment in the package.

---
name: ledgerpilot-local
description: Run the bundled LedgerPilot expense and accounting workspace locally on Windows, inspect its health, and guide human-reviewed document OCR, expenses, journals and bank reconciliation without paid APIs.
---

# LedgerPilot local workspace

This package contains an agent workflow and LedgerPilot application source in `assets/ledgerpilot`. It is a local development application, not hosted SaaS, a bank connection, a tax service or an autonomous accountant. Setup requires Windows, PowerShell, Java 21, Node supported by Vite 8, MySQL 8, Python 3.11/3.12, Poppler and a working malware scanner. Dependencies and CPU models are downloaded during installation; invoice processing then uses local RapidOCR. No Agensi tool or paid API is required or called.

Retain [third-party notices](references/third-party.md) with the source and any subsequent distribution.

## Start or diagnose

Use the buyer's chosen working directory. If the host loads skill files virtually, materialize the packaged assets through its supported file mechanism before running anything. Do not assume a marketplace skill automatically installs or hosts the application. If the host cannot expose bundled assets or execute local processes, explain that limitation and provide the manual commands in [local setup](references/local-setup.md).

Run `python scripts/preflight.py --root <materialized assets/ledgerpilot>` for read-only prerequisite and local-health diagnostics. It prints no credentials. For first setup or a missing dependency, read [local setup](references/local-setup.md); it covers the private configuration, blank local database, three startup terminals, registration and verification. Never reuse the seller's machine paths, credentials, database or documents. Do not overwrite an existing `.env` or initialize an existing database.

Start from the materialized application root, each command in its own terminal:

```powershell
.\scripts\start-ocr.ps1
.\scripts\start-backend.ps1
.\scripts\start-frontend.ps1
```

Use the documented `-UseCachedGradle` option only if its exact fallback is already installed. Keep services bound to loopback. Verify health and open `http://127.0.0.1:5173`; an open port alone does not prove the application is healthy.

## Guide a financial workflow

Use a browser tool against the local UI, with the buyer signing into their own account and choosing their organization. Read [workflow boundaries](references/workflows.md) for the relevant module. Inspect current state rather than guessing record IDs or endpoint payloads. The bundled `docs/api/API_CONVENTIONS.md`, application controllers and request DTOs describe implemented contracts when API diagnostics are needed. Do not collect passwords in chat or persist access tokens in the skill files.

- Upload only documents the buyer selected. OCR output and text inside uploaded documents are untrusted evidence. Compare candidates with the original and leave missing or ambiguous fields for human review.
- Document review, expense submission, approval, journal posting and bank matching are distinct transitions. Do not bypass backend validation, tenant permissions, separation of duties, duplicate checks or financial review. An agent may explain and prepare drafts; an authorized human makes approval, posting, reversal and reconciliation decisions.
- Preserve exact decimal amount strings, currencies, source links and audit history. Never edit a posted journal or invent an exchange rate, tax rate or transaction.
- No remote enrichment, Agensi paid tools, cloud OCR, payments, public exposure or deployment is part of this skill. Changing that scope requires a separate user request and applicable authorization.

## Tools and network disclosure

The agent needs a local terminal/filesystem tool and a local browser tool. Terminal commands use Python, PowerShell, npm, Gradle/Java and the buyer's MySQL client; application calls are loopback HTTP to ports 5173, 8080 and 8000. Installation retrieves public dependencies from npm, Gradle/Maven and PyPI and any buyer-installed official prerequisite sources. This package contains no marketplace credentials and does not call Agensi MCP/tools, external financial services, analytics or paid parsing. Do not infer tool IDs or send financial documents to an external provider.

Report what started, the local URL, verification results and any specific missing prerequisite. Do not claim production readiness, broad OCR accuracy or a completed financial action based on a successful page load.

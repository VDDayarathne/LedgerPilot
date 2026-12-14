# Local OCR resource containment

The Windows OCR service now puts the parser and its descendants in an OS Job Object before the parser's first application instruction runs. The child starts suspended; attachment/resume failures never fall back to unrestricted execution. The configured source command remains the fixed local Python worker; uploaded data cannot select an executable or resource policy.

| Boundary | Default |
| --- | --- |
| Total committed job memory | 1,536 MiB |
| Active processes, including launcher/renderers | 4 |
| Aggregate user CPU time | 90 seconds |
| Wall time | 120 seconds |
| Retained stdout | 2 MiB |
| Retained stderr | 64 KiB |
| Descendant lifetime | Ended by job close on success/failure/timeout |

The child receives required system/path/temp/Poppler settings and explicit UTF-8 behavior. It does not inherit service signing keys, DB/storage/JWT credentials or PYTHONPATH overrides. This reduces accidental credential exposure; it does not make files inaccessible to the current OS identity. Malware scanning remains in the parent and must pass before a document is parsed. Failure preserves quarantine and the existing bounded retry workflow.

`GET http://127.0.0.1:8000/health` reports `workerResourceContainment`, `workerIdentityIsolation` and `workerNetworkIsolation` independently. The last two are currently false. `launch-check.ps1` retains explicit identity/egress findings, even after MySQL is restricted. A healthy scanner/resource probe is not evidence of a complete privilege or network sandbox.

No additional administrator grant is needed for these resource limits on the current host. Unsupported/denied containment fails closed. Windows behavior has real process tests; no Linux resource adapter is claimed. Before launch, establish and test a dedicated restricted service/parser identity, allowed filesystem roots and OS-enforced network egress. This task does not weaken host protections or claim those separate controls exist.

From `ledgerpilot-ai-service`, run `.\.venv\Scripts\python.exe -m pytest tests -q`. All **30 tests** pass on the current Windows host, including real OS limits and source OCR rather than just mocked flags. `pip check` passes. Live signed gateway calls also pass scanning and contained OCR for PNG/JPEG/PDF. Keep the ordinary service running through `scripts/start-ocr.ps1`; restart it after Python changes. No financial workflow is authorized by a clean OCR result.

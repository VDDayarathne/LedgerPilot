"""Free OSV public advisory lookup. Sends public package names/versions only, never application data."""
import json
import sys
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
queries = json.loads((ROOT / 'ledgerpilot-backend/build/dependency-inventory.json').read_text())
for line in (ROOT / 'ledgerpilot-ai-service/requirements.lock.txt').read_text().splitlines():
    if '==' in line and not line.startswith('#'):
        name, version = line.split('==', 1)
        queries.append({'package': {'ecosystem': 'PyPI', 'name': name}, 'version': version})
findings = []
for start in range(0, len(queries), 100):
    batch = queries[start:start + 100]
    request = urllib.request.Request('https://api.osv.dev/v1/querybatch',
                                     data=json.dumps({'queries': batch}).encode(),
                                     headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(request, timeout=45) as response:
        results = json.load(response)['results']
    for package, result in zip(batch, results, strict=True):
        if result.get('vulns'):
            findings.append({'package': package, 'advisories': result['vulns']})
report = {'at': datetime.now(timezone.utc).isoformat(), 'packages': len(queries), 'findings': findings}
output = ROOT / 'ops-artifacts/dependency-audit.json'
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(json.dumps(report, indent=2))
print(json.dumps({'packages': len(queries), 'affectedPackages': len(findings)}))
for finding in findings:
    print(finding['package']['package']['name'], ', '.join(v['id'] for v in finding['advisories']))
sys.exit(bool(findings))

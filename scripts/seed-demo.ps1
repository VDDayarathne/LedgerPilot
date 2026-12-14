param([string]$BaseUrl = 'http://127.0.0.1:8080/api/v1')
$ErrorActionPreference = 'Stop'
$uri = [Uri]$BaseUrl
if ($uri.Host -notin @('127.0.0.1', 'localhost', '::1')) { throw 'Demo seeding is restricted to the local development API.' }
$email = 'local-review@ledgerpilot.example.test'
$password = 'Local review only! 2026'
function Send-Json([string]$Path, [object]$Body, [hashtable]$Headers = @{}) {
    Invoke-RestMethod -Method Post -Uri "$BaseUrl$Path" -Headers $Headers -ContentType 'application/json' -Body ($Body | ConvertTo-Json -Depth 8)
}
# Prove the development mailbox exists before creating any data.
Invoke-RestMethod -Uri "$BaseUrl/dev/mailbox?email=$email" | Out-Null
try { $session = Send-Json '/auth/login' @{ email = $email; password = $password } }
catch {
    Send-Json '/auth/register' @{ email = $email; password = $password; displayName = 'LedgerPilot Demo' } | Out-Null
    $messages = Invoke-RestMethod -Uri "$BaseUrl/dev/mailbox?email=$email"
    $token = ($messages | Where-Object type -eq 'VERIFICATION' | Select-Object -Last 1).token
    if (-not $token) { throw 'Demo identity already exists with different credentials. No password was changed.' }
    Send-Json '/auth/verify-email' @{ token = $token } | Out-Null
    $session = Send-Json '/auth/login' @{ email = $email; password = $password }
}
$headers = @{ Authorization = "Bearer $($session.accessToken)" }
$organizations = Invoke-RestMethod -Uri "$BaseUrl/organizations" -Headers $headers
$org = $organizations | Where-Object name -eq 'LedgerPilot Demo Studio' | Select-Object -First 1
if (-not $org) { $org = Send-Json '/organizations' @{ name = 'LedgerPilot Demo Studio' } $headers }
$session = Send-Json "/organizations/$($org.id)/select" @{} $headers
$headers = @{ Authorization = "Bearer $($session.accessToken)" }
foreach ($account in @(
    @{ code = '1000'; name = 'Operating bank'; type = 'ASSET' },
    @{ code = '1400'; name = 'Recoverable input tax'; type = 'ASSET' },
    @{ code = '2100'; name = 'Tax payable'; type = 'LIABILITY' },
    @{ code = '3000'; name = 'Owner equity'; type = 'EQUITY' },
    @{ code = '4000'; name = 'Service revenue'; type = 'INCOME' },
    @{ code = '5000'; name = 'Office and operations'; type = 'EXPENSE' }
)) {
    $existing = Invoke-RestMethod -Uri "$BaseUrl/ledger/accounts?q=$($account.code)&size=200" -Headers $headers
    if (-not ($existing.content | Where-Object code -eq $account.code)) { Send-Json '/ledger/accounts' $account $headers | Out-Null }
}
$periods = Invoke-RestMethod -Uri "$BaseUrl/ledger/periods?size=200" -Headers $headers
if (-not ($periods.content | Where-Object { $_.startDate -le '2026-12-31' -and $_.endDate -ge '2026-12-01' })) {
    Send-Json '/ledger/periods' @{ name = 'December 2026'; startDate = '2026-12-01'; endDate = '2026-12-31' } $headers | Out-Null
}
Write-Output "Local demo ready: $email / $password"
Write-Output 'No payments, external email, tax advice, or financial postings are created.'

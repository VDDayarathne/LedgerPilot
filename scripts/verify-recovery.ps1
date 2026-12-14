param([Parameter(Mandatory)][string]$RecoveryRoot,[string]$BaseUrl='http://127.0.0.1:8081/api/v1')
$ErrorActionPreference='Stop'
$uri=[Uri]$BaseUrl
if($uri.Host -notin @('localhost','127.0.0.1') -or $uri.Port -ne 8081){throw 'This drill only targets the isolated loopback recovery app on 8081.'}
$root=(Resolve-Path -LiteralPath $RecoveryRoot).Path
function Get-Recovered([string]$Path){Invoke-RestMethod "$BaseUrl$Path" -Headers $script:headers}
function Post-Recovered([string]$Path,$Body){Invoke-RestMethod "$BaseUrl$Path" -Method Post -Headers $script:headers -ContentType 'application/json' -Body ($Body|ConvertTo-Json -Depth 6)}
$script:headers=@{}
$session=Post-Recovered '/auth/login' @{email='finance-review@ledgerpilot.example.test';password='Local review only! 2026'}
$script:headers=@{Authorization="Bearer $($session.accessToken)"}
$organizations=Get-Recovered '/organizations'
$organization=$organizations|Where-Object name -eq 'LedgerPilot Demo Studio'|Select-Object -First 1
if(!$organization){throw 'Canonical synthetic demo organization is missing.'}
$session=Post-Recovered "/organizations/$($organization.id)/select" @{}
$script:headers=@{Authorization="Bearer $($session.accessToken)"}
$documents=Get-Recovered '/documents?size=100'
$source=$documents.content|Where-Object filename -eq 'sample-receipt.pdf'|Select-Object -First 1
if(!$source){throw 'Reviewed PDF fixture is missing.'}
$document=Get-Recovered "/documents/$($source.id)"
if($document.reviews.Count -lt 1){throw 'Recovered document has no saved human review.'}
$download=Join-Path $root 'verified-source.pdf'
Invoke-WebRequest "$BaseUrl/documents/$($source.id)/content" -Headers $script:headers -OutFile $download
if((Get-FileHash -LiteralPath $download).Hash -ne $source.sha256){throw 'Recovered decrypted PDF differs from its source hash.'}
$expenses=Get-Recovered '/expenses?status=APPROVED&size=100'
if($expenses.content.Count -lt 2){throw 'Approved demo expenses were not recovered.'}
$journals=Get-Recovered '/journals?status=POSTED&size=100'
if($journals.content.Count -lt 4){throw 'Posted journals/reversal/replacement were not recovered.'}
$banks=Get-Recovered '/bank-accounts'
$bank=$banks|Where-Object name -eq 'Demo operating bank'|Select-Object -First 1
if(!$bank){throw 'Demo bank record is missing.'}
$summary=Get-Recovered "/bank-accounts/$($bank.id)/summary"
if($summary.transactions -ne 3 -or $summary.reconciled -ne 1 -or $summary.unmatched -ne 2 -or [decimal]$summary.outgoing -ne 241 -or [decimal]$summary.matchedOutgoing -ne 118 -or [decimal]$summary.remainingOutgoing -ne 123){throw 'Recovered reconciliation totals differ from accepted Phase 6 demo.'}
$history=Get-Recovered "/bank-accounts/$($bank.id)/reconciliations"
if(@($history.content|Where-Object status -eq 'UNMATCHED').Count -ne 1 -or @($history.content|Where-Object status -eq 'CONFIRMED').Count -ne 1){throw 'Recovered confirmation/unmatch history differs.'}
$imports=Get-Recovered "/bank-accounts/$($bank.id)/imports?size=100"
$statement=$imports.content|Where-Object filename -eq 'bank-phase6-demo.csv'|Select-Object -First 1
if(!$statement){throw 'Preserved bank source is missing.'}
$csv=Join-Path $root 'verified-bank-source.csv'
Invoke-WebRequest "$BaseUrl/bank-accounts/$($bank.id)/imports/$($statement.id)/source" -Headers $script:headers -OutFile $csv
if((Get-FileHash -LiteralPath $csv).Hash -ne (Get-FileHash -LiteralPath "$PSScriptRoot/../tests/fixtures/bank-phase6-demo.csv").Hash){throw 'Recovered decrypted CSV differs from the original fixture.'}
$report=@{at=[DateTime]::UtcNow.ToString('o');sourceDecryptionHash=$true;reviewHistory=$true;approvedExpenses=$true;postedJournals=$true;bankSourceDecryptionHash=$true;reconciliationHistory=$true;outgoing=$summary.outgoing;matched=$summary.matchedOutgoing;remaining=$summary.remainingOutgoing;passed=$true}
$report|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $root 'application-verification.json')
$report|ConvertTo-Json

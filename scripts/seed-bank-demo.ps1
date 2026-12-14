param([string]$BaseUrl='http://127.0.0.1:8080/api/v1')
$ErrorActionPreference='Stop'
if(([Uri]$BaseUrl).Host -notin @('localhost','127.0.0.1','::1')){throw 'Synthetic bank setup is restricted to the local development API.'}
Invoke-RestMethod "$BaseUrl/dev/mailbox?email=local-review@ledgerpilot.example.test"|Out-Null
function Post-Local($path,$body,$headers=@{}){Invoke-RestMethod -Method Post -Uri "$BaseUrl$path" -Headers $headers -ContentType 'application/json' -Body ($body|ConvertTo-Json -Depth 14)}
function Login-Local($email){Post-Local '/auth/login' @{email=$email;password='Local review only! 2026'}}
function Headers($session){@{Authorization="Bearer $($session.accessToken)"}}
$owner=Login-Local 'local-review@ledgerpilot.example.test'
$organizations=Invoke-RestMethod "$BaseUrl/organizations" -Headers (Headers $owner)
$org=$organizations|Where-Object name -eq 'LedgerPilot Demo Studio'|Select-Object -First 1
if(-not $org){throw 'Run seed-demo.ps1 and seed-expense-demo.ps1 first.'}
$owner=Post-Local "/organizations/$($org.id)/select" @{} (Headers $owner)
$ownerHeaders=Headers $owner
$config=Invoke-RestMethod "$BaseUrl/expenses/configuration" -Headers $ownerHeaders
$category=$config.categories|Where-Object code -eq 'OFFICE'|Select-Object -First 1
$department=$config.departments|Where-Object code -eq 'OPS'|Select-Object -First 1
$accounts=Invoke-RestMethod "$BaseUrl/ledger/accounts?size=200" -Headers $ownerHeaders
$bankLedger=$accounts.content|Where-Object code -eq '1000'|Select-Object -First 1
if(-not $category -or -not $bankLedger){throw 'Synthetic setup needs the existing office category and 1000 asset ledger.'}
$expenses=Invoke-RestMethod "$BaseUrl/expenses?size=100" -Headers $ownerHeaders
$expense=$expenses.content|Where-Object description -eq 'Bank reconciliation demo office supplies'|Select-Object -First 1
if(-not $expense){
    $sources=Invoke-RestMethod "$BaseUrl/expenses/sources?size=100" -Headers $ownerHeaders
    $source=$sources.content|Where-Object filename -eq 'sample-receipt.png'|Select-Object -First 1
    if(-not $source){throw 'Review the synthetic PNG receipt before running this setup.'}
    $expense=Post-Local '/expenses' @{documentId=$source.documentId;fields=@{description='Bank reconciliation demo office supplies';categoryId=$category.id;departmentId=$department.id;project='Phase 6 local verification';lines=@(@{description='Office supply bank payment';net=$source.subtotal;tax=$source.tax})}} $ownerHeaders
}
if($expense.status -eq 'DRAFT'){$expense=Post-Local "/expenses/$($expense.id)/submit" @{version=$expense.version;comment='Synthetic local bank reconciliation fixture; source checked.'} $ownerHeaders}
$finance=$null
foreach($email in @('approver-review@ledgerpilot.example.test','finance-review@ledgerpilot.example.test')){
    $session=Login-Local $email
    $session=Post-Local "/organizations/$($org.id)/select" @{} (Headers $session)
    $headers=Headers $session
    $detail=Invoke-RestMethod "$BaseUrl/expenses/$($expense.id)" -Headers $headers
    if($detail.expense.status -eq 'SUBMITTED'){
        $run=$detail.runs|Where-Object id -eq $detail.expense.activeRunId|Select-Object -First 1
        $task=$run.tasks|Where-Object canVote|Select-Object -First 1
        if($task){Post-Local "/expenses/$($expense.id)/decisions" @{decision='APPROVE';taskId=$task.id;version=$detail.expense.version;comment='Verified synthetic receipt for local bank matching acceptance.'} $headers|Out-Null}
    }
    if($email -eq 'finance-review@ledgerpilot.example.test'){$finance=$session}
}
$detail=Invoke-RestMethod "$BaseUrl/expenses/$($expense.id)" -Headers $ownerHeaders
if($detail.expense.status -ne 'APPROVED'){throw 'The configured workflow still has pending independent approval stages.'}
$journal=Post-Local '/journals' @{expenseId=$expense.id;draft=@{accountingDate='2026-12-16';offsetAccountId=$bankLedger.id;taxTreatment='EXPENSE';taxCodeId=$null;lineAccountIds=@($category.accountId);reason='Synthetic paid expense posted to the bank asset solely for local reconciliation tests.'}} $ownerHeaders
if($journal.status -eq 'DRAFT'){$journal=Post-Local "/journals/$($journal.id)/review" @{version=$journal.version;comment='Synthetic source, bank mapping and exact 118.00 balance reviewed.'} $ownerHeaders}
if($journal.status -eq 'READY_FOR_REVIEW'){$journal=Post-Local "/journals/$($journal.id)/post" @{version=$journal.version;comment='Explicit accountant posting of a synthetic local bank fixture. No real payment occurs.'} (Headers $finance)}
if($journal.status -ne 'POSTED'){throw 'The synthetic bank journal is not posted.'}
$fixtures=Join-Path (Split-Path $PSScriptRoot) 'tests/fixtures'
New-Item -ItemType Directory -Path $fixtures -Force|Out-Null
$header='transactionId,date,description,reference,amount,currency'
$line="DEMO-BANK-001,2026-12-16,Office supply payment,$($journal.number),-118.00,LKR"
Set-Content -LiteralPath (Join-Path $fixtures 'bank-phase6-demo.csv') -Value "$header`r`n$line`r`nDEMO-BANK-FEE-001,2026-12-16,Unposted sample bank fee,FEE-DEMO,-5.00,LKR" -Encoding utf8
Set-Content -LiteralPath (Join-Path $fixtures 'bank-phase6-exact-duplicate.csv') -Value "$header`r`n$($line.Replace('-118.00','-118.000'))" -Encoding utf8
Set-Content -LiteralPath (Join-Path $fixtures 'bank-phase6-possible-duplicate.csv') -Value "$header`r`n$($line.Replace('DEMO-BANK-001','DEMO-BANK-002'))" -Encoding utf8
Set-Content -LiteralPath (Join-Path $fixtures 'bank-phase6-conflict.csv') -Value "$header`r`n$($line.Replace('-118.00','-117.00'))" -Encoding utf8
Write-Output "Synthetic bank ledger fixture ready: $($journal.number), credit 1000 for LKR 118.00. CSV fixtures are in tests/fixtures. No real bank payment or reconciliation was performed by setup."

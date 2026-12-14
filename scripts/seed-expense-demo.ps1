param([string]$BaseUrl='http://127.0.0.1:8080/api/v1')
$ErrorActionPreference='Stop'
if(([Uri]$BaseUrl).Host -notin @('127.0.0.1','localhost','::1')){throw 'Expense demo seeding is local only.'}
# Public synthetic test identities. The dev mailbox must exist; no real mail is sent.
$password='Local review only! 2026'
function Post-Json($path,$body,$headers=@{}){Invoke-RestMethod -Method Post -Uri "$BaseUrl$path" -Headers $headers -ContentType 'application/json' -Body ($body|ConvertTo-Json -Depth 12)}
Invoke-RestMethod "$BaseUrl/dev/mailbox?email=local-review@ledgerpilot.example.test"|Out-Null
$owner=Post-Json '/auth/login' @{email='local-review@ledgerpilot.example.test';password=$password}
$headers=@{Authorization="Bearer $($owner.accessToken)"}
$organizations=Invoke-RestMethod "$BaseUrl/organizations" -Headers $headers
$org=$organizations|Where-Object name -eq 'LedgerPilot Demo Studio'|Select-Object -First 1
if(-not $org){throw 'Run seed-demo.ps1 first.'}
$owner=Post-Json "/organizations/$($org.id)/select" @{} $headers
$headers=@{Authorization="Bearer $($owner.accessToken)"}
foreach($person in @(@{email='approver-review@ledgerpilot.example.test';name='Demo Approver';role='APPROVER'},@{email='finance-review@ledgerpilot.example.test';name='Demo Finance';role='ACCOUNTANT'})){
    try{$session=Post-Json '/auth/login' @{email=$person.email;password=$password}}
    catch{
        Post-Json '/auth/register' @{email=$person.email;password=$password;displayName=$person.name}|Out-Null
        $messages=Invoke-RestMethod "$BaseUrl/dev/mailbox?email=$($person.email)"
        $token=($messages|Where-Object type -eq 'VERIFICATION'|Select-Object -Last 1).token
        if(-not $token){throw 'Existing demo identity has different credentials; no password was changed.'}
        Post-Json '/auth/verify-email' @{token=$token}|Out-Null
        $session=Post-Json '/auth/login' @{email=$person.email;password=$password}
    }
    $membership=Invoke-RestMethod "$BaseUrl/members?size=200" -Headers $headers
    if(-not ($membership.content|Where-Object email -eq $person.email)){
        Post-Json '/invitations' @{email=$person.email;role=$person.role} $headers|Out-Null
        $messages=Invoke-RestMethod "$BaseUrl/dev/mailbox?email=$($person.email)"
        $token=($messages|Where-Object type -eq 'INVITATION'|Select-Object -Last 1).token
        if(-not $token){throw 'Local invitation token missing.'}
        Post-Json '/invitations/accept' @{token=$token} @{Authorization="Bearer $($session.accessToken)"}|Out-Null
    }
}
$config=Invoke-RestMethod "$BaseUrl/expenses/configuration" -Headers $headers
if(-not ($config.categories|Where-Object code -eq 'OFFICE')){
    $accounts=Invoke-RestMethod "$BaseUrl/ledger/accounts?q=5000&size=100" -Headers $headers
    $account=$accounts.content|Where-Object code -eq '5000'|Select-Object -First 1
    Post-Json '/expense-categories' @{code='OFFICE';name='Office operations';accountId=$account.id} $headers|Out-Null
}
if(-not ($config.departments|Where-Object code -eq 'OPS')){Post-Json '/expense-departments' @{code='OPS';name='Operations'} $headers|Out-Null}
Write-Output 'Local expense demo members and categories are ready. No approvals, postings, or payments were created.'

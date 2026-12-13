# Run from the repository root with the full native stack already running.
$ErrorActionPreference='Stop'
. ./scripts/tools.ps1 -Full
$api='http://127.0.0.1:8080/api'
$token=Invoke-RestMethod "$api/token" -SessionVariable browser
Invoke-RestMethod "$api/login" -WebSession $browser -Method Post -Body @{username='admin';password=(Get-Content .local/password);_csrf=$token.token}|Out-Null
$headers=@{'X-CSRF-TOKEN'=(Invoke-RestMethod "$api/token" -WebSession $browser).token;'Idempotency-Key'=[guid]::NewGuid().ToString()}
$number=[int](Get-Content .local/worker.pid)
$worker=Get-CimInstance Win32_Process -Filter "ProcessId=$number"
if(!$worker -or !$worker.CommandLine.Contains('backend/target/platform-0.1.0.jar')){throw 'Worker not running'}
Stop-Process -Id $number
try{
 $body=@{src='AC-1033';dst='AC-1034';country='US';amount='17.12'}|ConvertTo-Json
 $tx=Invoke-RestMethod "$api/transactions" -WebSession $browser -Headers $headers -Method Post -ContentType 'application/json' -Body $body
 Start-Sleep 3
 $pending=Invoke-RestMethod "$api/metrics" -WebSession $browser
 if($pending.Outbox -ne 0){throw 'Producer did not drain'}
 if((Invoke-RestMethod "$api/alerts" -WebSession $browser).aggregate_id -contains $tx.id){throw 'Worker still receiving'}
 Write-Output "Worker offline, outbox drained for $($tx.id)"
}finally{
 $env:SPRING_PROFILES_ACTIVE='worker'
 $env:PORT='8081'
 $env:SPRING_MAIL_HOST='127.0.0.1'
 $env:SPRING_MAIL_PORT='1025'
 $env:BROKERS=(Select-String 'INFRA_READY' infra.log | Select-Object -Last 1).Line.Split(' ')[-1]
 . ./scripts/tracing.ps1
 $env:OTEL_SERVICE_NAME='aegis-worker'
 (Start-Process java -ArgumentList "$agent -Xmx512m -jar backend/target/platform-0.1.0.jar" -WindowStyle Hidden -RedirectStandardOutput "$pwd/worker.log" -RedirectStandardError "$pwd/worker.err.log" -PassThru).Id|Set-Content .local/worker.pid
}
for($i=0;$i -lt 90;$i++){
 $events=(Invoke-RestMethod "$api/alerts" -WebSession $browser)|Where-Object {$_.aggregate_id -eq $tx.id}
 if($events.kind -contains $tx.state){
  if(($events.seq|Sort-Object -Unique).Count -ne $events.Count){throw 'Duplicate projection'}
  Write-Output "Recovered $($events.Count) events through $($tx.state)"
  return
 }
 Start-Sleep 2
}
throw 'Consumer recovery timed out'

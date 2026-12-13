# Generate one synthetic instruction, then check the same trace in both JVMs.
$ErrorActionPreference='Stop'
$api='http://127.0.0.1:8080/api'
$token=Invoke-RestMethod "$api/token" -SessionVariable browser
Invoke-RestMethod "$api/login" -WebSession $browser -Method Post -Body @{username='admin';password=(Get-Content .local/password);_csrf=$token.token}|Out-Null
$headers=@{'X-CSRF-TOKEN'=(Invoke-RestMethod "$api/token" -WebSession $browser).token;'Idempotency-Key'=[guid]::NewGuid().ToString()}
$body=@{src='AC-1037';dst='AC-1038';country='US';amount='11.09'}|ConvertTo-Json
$payment=Invoke-RestMethod "$api/transactions" -WebSession $browser -Headers $headers -Method Post -ContentType 'application/json' -Body $body -ResponseHeadersVariable response
$trace=[string]($response['X-Trace-ID']|Select-Object -First 1)
if(!$trace){throw 'Trace header absent. Use the full native profile.'}
Write-Output "$($payment.id) http://127.0.0.1:16686/trace/$trace"
for($i=0;$i -lt 30;$i++){
 Start-Sleep 2
 $result=Invoke-RestMethod "http://127.0.0.1:16686/api/traces/$trace" -SkipHttpErrorCheck
 if(!$result.data){continue}
 $services=$result.data[0].processes.PSObject.Properties.Value.serviceName
 if($services -contains 'aegis-worker' -and $services -contains 'aegis-api'){
  Write-Output "Verified $($result.data[0].spans.Count) spans across $services"
  return
 }
}
throw 'Expected one distributed trace across both application services'

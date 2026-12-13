$ErrorActionPreference='Stop'
$env:DEMO_PASSWORD=Get-Content .local/password
foreach($rate in 100,500,1000){
 $env:RATE="$rate"
 $api=Get-Process -Id (Get-Content .local/api.pid)
 $start=$api.CPU
 $timer=[Diagnostics.Stopwatch]::StartNew()
 $load=Start-Process k6 -ArgumentList 'run --quiet benchmarks/read.js' -PassThru -WindowStyle Hidden -RedirectStandardError "$pwd/k6-$rate.log"
 $peak=0
 while(!$load.HasExited){$api.Refresh();$peak=[Math]::Max([long]$peak,$api.WorkingSet64);Start-Sleep -Milliseconds 250}
 if($load.ExitCode){throw "k6 $rate failed"}
 $api.Refresh()
 @{peakRssMiB=[Math]::Round($peak/1MB,1);meanCores=[Math]::Round(($api.CPU-$start)/$timer.Elapsed.TotalSeconds,2)}|ConvertTo-Json|Set-Content "benchmarks/$rate-resources.json"
}

$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/.."
# Only terminate processes matching both the recorded PID and the project command.
$expected=@{jaeger='jaeger.exe';ui='node_modules/next/dist/bin/next start';api='backend/target/platform-0.1.0.jar';worker='backend/target/platform-0.1.0.jar';mail='mailpit.exe';prom='prometheus.exe';grafana='grafana.exe';keycloak='kc.bat';infra='dev.aegis.LocalInfra'}
foreach($service in 'ui','worker','api','jaeger','grafana','prom','keycloak','mail','infra'){
 $file=".local/$service.pid"
 if(!(Test-Path $file)){continue}
 $number=[int](Get-Content $file)
 $proc=Get-CimInstance Win32_Process -Filter "ProcessId=$number"
 if(!$proc -or !$proc.CommandLine.Contains($expected[$service])){continue}
 if($service -eq 'infra'){
  $infraPid=Get-Content .local/pg/postmaster.pid -TotalCount 1
  $pg=Get-CimInstance Win32_Process -Filter "ProcessId=$infraPid"
  if($pg.Name -eq 'postgres.exe' -and $pg.ExecutablePath){
   $ctl=Join-Path (Split-Path $pg.ExecutablePath) pg_ctl.exe
   & $ctl stop -D "$pwd/.local/pg" -m fast
  }
 }
 if($service -eq 'keycloak'){
  Get-CimInstance Win32_Process -Filter "ParentProcessId=$number" | Where-Object {$_.CommandLine -match 'keycloak'} | ForEach-Object {Stop-Process -Id $_.ProcessId}
 }
 Stop-Process -Id $number -ErrorAction SilentlyContinue
}

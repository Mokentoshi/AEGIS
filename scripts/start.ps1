param([switch]$Full)
$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/.."
. ./scripts/tools.ps1 -Full:$Full
function Wait-AegisEndpoint([string]$Url){
 for($i=0;$i -lt 150;$i++){
  try{Invoke-WebRequest -UseBasicParsing -Uri $Url -TimeoutSec 3 |Out-Null;return}catch{Start-Sleep 2}
 }
 throw "Timeout: $Url. Check service logs in the project root."
}
$ports=@(3000,8080,8081,55432)
if($Full){$ports+=@(16686,16685,4318,8180,8025,1025,3100,9090)}
$busy=Get-NetTCPConnection -State Listen -LocalPort $ports -ErrorAction SilentlyContinue
if($busy){throw "Ports already in use: $($busy.LocalPort). Stop existing services first."}
New-Item -ItemType Directory -Force .local |Out-Null
if(!(Test-Path .local/password)){[guid]::NewGuid().ToString('N')|Set-Content .local/password -Encoding ascii}
mvn.cmd -B -ntp -f backend/pom.xml package dependency:build-classpath "-Dmdep.outputFile=target/cp"
if($LASTEXITCODE){throw 'Backend build failed'}
Push-Location frontend
try{
 npm.cmd ci
 if($LASTEXITCODE){throw 'npm ci failed'}
 npm.cmd run build
 if($LASTEXITCODE){throw 'Next build failed'}
}finally{Pop-Location}
if($Full){
 ./scripts/identity.ps1
 Wait-AegisEndpoint http://127.0.0.1:8180/realms/aegis
}
$cp=(Get-Content backend/target/cp -Raw).Trim()
$infra=Start-Process java -ArgumentList "-cp `"backend/target/test-classes;backend/target/classes;$cp`" dev.aegis.LocalInfra" -WindowStyle Hidden -RedirectStandardOutput "$pwd/infra.log" -RedirectStandardError "$pwd/infra.err.log" -PassThru
$infra.Id|Set-Content .local/infra.pid
for($i=0;$i -lt 120;$i++){
 if($infra.HasExited){throw 'Infrastructure stopped. Check infra.log and infra.err.log'}
 if(Select-String 'INFRA_READY' infra.log){break}
 Start-Sleep 2
}
./scripts/services.ps1 -Full:$Full
Wait-AegisEndpoint http://127.0.0.1:8080/actuator/health
Wait-AegisEndpoint http://127.0.0.1:8081/actuator/health
(Start-Process node -WorkingDirectory "$pwd/frontend" -ArgumentList 'node_modules/next/dist/bin/next start -H 127.0.0.1 -p 3000' -WindowStyle Hidden -RedirectStandardOutput "$pwd/ui.log" -RedirectStandardError "$pwd/ui.err.log" -PassThru).Id |Set-Content .local/ui.pid
Wait-AegisEndpoint http://127.0.0.1:3000/api/token
if($Full){./scripts/monitor.ps1;Wait-AegisEndpoint http://127.0.0.1:3100/api/health}
Write-Host 'AEGIS http://127.0.0.1:3000 - admin - read .local/password'

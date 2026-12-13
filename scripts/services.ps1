param([switch]$Full)
$ErrorActionPreference='Stop'
$agent=''
if($Full){
 . ./scripts/tracing.ps1
 (Start-Process .tools/jaeger-2.23.0-windows-amd64/jaeger.exe -ArgumentList '--config=monitoring/jaeger.yaml' -PassThru -WindowStyle Hidden -RedirectStandardError "$pwd/jaeger.log").Id|Set-Content .local/jaeger.pid
 $env:OIDC_ISSUER='http://127.0.0.1:8180/realms/aegis'
 $env:SPRING_MAIL_HOST='127.0.0.1'
 $env:SPRING_MAIL_PORT='1025'
}
$env:DEMO_PASSWORD=Get-Content .local/password
$env:BROKERS=(Select-String 'INFRA_READY' infra.log | Select-Object -Last 1).Line.Split(' ')[-1]
foreach($role in @('api','worker')){
 $env:PORT=if($role -eq 'api'){'8080'}else{'8081'}
 $env:DEMO=if($role -eq 'api'){'true'}else{'false'}
 $env:SPRING_PROFILES_ACTIVE=$role
 $env:OTEL_SERVICE_NAME="aegis-$role"
 $process=Start-Process java -ArgumentList "$agent -Xmx512m -jar backend/target/platform-0.1.0.jar" -WindowStyle Hidden -RedirectStandardOutput "$pwd/$role.log" -RedirectStandardError "$pwd/$role.err.log" -PassThru
 $process.Id |Set-Content ".local/$role.pid"
 if($role -eq 'api'){Start-Sleep 2}
}

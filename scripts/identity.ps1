$ErrorActionPreference='Stop'
$env:DEMO_PASSWORD=Get-Content .local/password
$kc="$pwd/.tools/keycloak-26.8.2"
New-Item -ItemType Directory -Force "$kc/data/import"|Out-Null
Copy-Item infrastructure/aegis-realm.json "$kc/data/import/aegis-realm.json"
(Start-Process .tools/mailpit.exe -ArgumentList '--listen 127.0.0.1:8025 --smtp 127.0.0.1:1025' -WindowStyle Hidden -RedirectStandardError "$pwd/mail.log" -PassThru).Id|Set-Content .local/mail.pid
(Start-Process "$kc/bin/kc.bat" -ArgumentList 'start-dev --import-realm --http-port=8180 --http-host=127.0.0.1 --hostname=http://127.0.0.1:8180' -WindowStyle Hidden -RedirectStandardOutput "$pwd/keycloak.log" -RedirectStandardError "$pwd/keycloak.err.log" -PassThru).Id|Set-Content .local/keycloak.pid

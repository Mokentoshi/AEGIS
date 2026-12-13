$ErrorActionPreference='Stop'
if(!(Test-Path .env)){
 @("DEMO_PASSWORD=$([guid]::NewGuid().ToString('N'))","DB_PASSWORD=$([guid]::NewGuid().ToString('N'))")|Set-Content .env -Encoding ascii
}
docker compose --profile full up -d --build
if($LASTEXITCODE){throw 'Compose failed'}
Write-Host 'Open http://127.0.0.1:3000 as admin. Read DEMO_PASSWORD in .env.'

$ErrorActionPreference='Stop'
$root=(Get-Location).Path
$env:GF_SERVER_HTTP_ADDR="127.0.0.1"
$env:GF_SERVER_HTTP_PORT="3100"
$env:GF_SECURITY_ADMIN_PASSWORD=Get-Content .local/password
$env:GF_PATHS_PROVISIONING="$root/monitoring/provisioning"
$env:PROM_URL="http://127.0.0.1:9090"
$env:DASHBOARD_DIR="$root/monitoring/dashboards"
$env:GF_ANALYTICS_REPORTING_ENABLED='false'
(Start-Process .tools/prometheus-3.8.1.windows-amd64/prometheus.exe -ArgumentList '--config.file=monitoring/prometheus.yml --storage.tsdb.path=.local/metrics --web.listen-address=127.0.0.1:9090' -WindowStyle Hidden -PassThru -RedirectStandardError "$root/prom.log").Id|Set-Content .local/prom.pid
(Start-Process .tools/grafana-12.3.1/bin/grafana.exe -WorkingDirectory "$root/.tools/grafana-12.3.1" -ArgumentList 'server' -WindowStyle Hidden -PassThru -RedirectStandardError "$root/grafana.err.log" -RedirectStandardOutput "$root/grafana.log").Id|Set-Content .local/grafana.pid

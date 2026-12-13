param([switch]$Full)
$ErrorActionPreference='Stop'
New-Item .tools -ItemType Directory -Force | Out-Null
function Install-AegisArchive([string]$Url,[string]$Hash,[string]$Marker){
 if(Test-Path ".tools/$Marker"){return}
 $zip=".tools/$(Split-Path $Url -Leaf)"
 if(!(Test-Path $zip)){
  curl.exe -fsSL --retry 2 $Url -o $zip
  if($LASTEXITCODE){throw "Download failed: $Url"}
 }
 if((Get-FileHash $zip).Hash -ne $Hash){throw "Checksum mismatch for $zip"}
 tar.exe -xf $zip -C .tools
 if($LASTEXITCODE -or !(Test-Path ".tools/$Marker")){throw "Extraction failed: $Marker"}
}
if(Test-Path .tools/jdk-25.0.5.1/bin/java.exe){$env:JAVA_HOME=(Resolve-Path .tools/jdk-25.0.5.1).Path}
if(!$env:JAVA_HOME -or !(Test-Path "$env:JAVA_HOME/bin/javac.exe")){throw 'Set JAVA_HOME to JDK 25'}
Install-AegisArchive https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip 0D7125E8C91097B36EDB990EA5934E6C68B4440EEF4EA96510A0F6815E7EEADB apache-maven-3.9.11/bin/mvn.cmd
Install-AegisArchive https://nodejs.org/dist/v24.24.0/node-v24.24.0-win-x64.zip 97CDE0E6F2BFC44422CDB37EA507CA06F257B8BD70852EE532D44684E46561FC node-v24.24.0-win-x64/node.exe
$env:Path="$env:JAVA_HOME/bin;$pwd/.tools/apache-maven-3.9.11/bin;$pwd/.tools/node-v24.24.0-win-x64;$pwd/.tools/k6-v1.4.2-windows-amd64;$env:Path"
$env:NEXT_TELEMETRY_DISABLED=1
if($Full){
 Install-AegisArchive https://github.com/jaegertracing/jaeger/releases/download/v2.23.0/jaeger-2.23.0-windows-amd64.zip 56ECCF9D72DF52B65FC1BCBE0CB3C9CD566681DE99274F1E8ECF07A7F9BF9F4C jaeger-2.23.0-windows-amd64/jaeger.exe
 $otel='.tools/opentelemetry-javaagent-2.34.0.jar'
 if(!(Test-Path $otel)){curl.exe -fsSL --retry 2 https://repo.maven.apache.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/2.34.0/opentelemetry-javaagent-2.34.0.jar -o $otel}
 if((Get-FileHash $otel).Hash -ne 'DA44154CEA128257779C8A782B9651FD7C0C6AA177CD3810F9A867AC8509555D'){throw 'Invalid OpenTelemetry agent checksum'}
 Install-AegisArchive https://github.com/keycloak/keycloak/releases/download/26.8.2/keycloak-26.8.2.zip 321FFEE62EC28FAB18FE885D8CD62CC814EDCE72A35CD062DC81B504C1A406B3 keycloak-26.8.2/bin/kc.bat
 Install-AegisArchive https://github.com/axllent/mailpit/releases/download/v1.28.0/mailpit-windows-amd64.zip CF5888C8C4129ACE77A41D91CADC3574807CCE279C4EE90D5292754DE0EBC1B2 mailpit.exe
 Install-AegisArchive https://github.com/prometheus/prometheus/releases/download/v3.8.1/prometheus-3.8.1.windows-amd64.zip 39F0708AC99E8A957A414572386435E9B124DDE8D2B8520064D6EED5B4E20FAC prometheus-3.8.1.windows-amd64/prometheus.exe
 Install-AegisArchive https://dl.grafana.com/oss/release/grafana-12.3.1.windows-amd64.zip EDB9B0DA6013C2BC2DC791EB324812B4E1A8F7BCCDADAB6270E2D0DCE02218DE grafana-12.3.1/bin/grafana.exe
 Install-AegisArchive https://github.com/grafana/k6/releases/download/v1.4.2/k6-v1.4.2-windows-amd64.zip D8CA4C563E508BE066ED1DEA792B910A2C705D862E74C05E2FA2E3DA2648526D k6-v1.4.2-windows-amd64/k6.exe
}

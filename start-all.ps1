# Lance les 7 microservices de MiniERP Cloud, chacun dans sa propre fenêtre.
# Prérequis : PostgreSQL (docker compose up -d postgres, ou PostgreSQL local) démarré, fichier .env rempli, Java 17+ et Maven installés.
# Usage :  powershell -ExecutionPolicy Bypass -File .\start-all.ps1
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not (Test-Path "$root\.env")) { Write-Host "Fichier .env manquant : copiez .env.example en .env" -ForegroundColor Red; exit 1 }

Write-Host "Compilation de tous les services..." -ForegroundColor Cyan
Push-Location $root
mvn -q -DskipTests install
if ($LASTEXITCODE -ne 0) { Pop-Location; Write-Host "Echec de la compilation" -ForegroundColor Red; exit 1 }
Pop-Location

$services = "auth-service","sales-service","purchase-service","inventory-service","analytics-service","einvoice-service","api-gateway"
foreach ($s in $services) {
    $jar = Get-ChildItem "$root\$s\target\$s-*.jar" | Select-Object -First 1
    Start-Process -WindowStyle Minimized -FilePath "cmd.exe" -WorkingDirectory "$root\$s" `
        -ArgumentList "/k", "title $s && java -jar `"$($jar.FullName)`""
    Write-Host "Démarrage de $s" -ForegroundColor Green
    Start-Sleep -Seconds 3
}
Write-Host ""
Write-Host "Gateway  : http://localhost:8090  (Swagger : http://localhost:8090/swagger-ui.html)"
Write-Host "WSDL SOAP: http://localhost:8096/ws/einvoice.wsdl"

# Arrête les microservices lancés par start-all.ps1 (processus java des 7 services).
$names = "auth-service","sales-service","purchase-service","inventory-service","analytics-service","einvoice-service","api-gateway"
Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object {
    $cmd = $_.CommandLine; $names | Where-Object { $cmd -like "*$_-*.jar*" }
} | ForEach-Object { Stop-Process -Id $_.ProcessId -Force; Write-Host "Arrêt : $($_.ProcessId)" }
Get-Process cmd -ErrorAction SilentlyContinue | Where-Object { $names -contains $_.MainWindowTitle } | Stop-Process -Force
Write-Host "Services arrêtés."

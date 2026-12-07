# Deploie MiniERP Cloud sur le Kubernetes de Docker Desktop.
# Usage (depuis la racine du projet) :
#     powershell -ExecutionPolicy Bypass -File k8s\deploy.ps1          # images deja construites
#     powershell -ExecutionPolicy Bypass -File k8s\deploy.ps1 -Build   # reconstruit les images avant
# Prerequis : Docker Desktop > Settings > Kubernetes > Enable Kubernetes ; fichier .env rempli.
param([switch]$Build)
$ErrorActionPreference = 'Continue'   # les commandes natives (docker, kubectl) ecrivent sur stderr
$root = Split-Path -Parent $PSScriptRoot
$k8s  = $PSScriptRoot
Set-Location $root

function Step($m) { Write-Host "`n==> $m" -ForegroundColor Cyan }

Step "Verification du cluster"
$ctx = (kubectl config current-context) 2>$null
if ($ctx -ne 'docker-desktop') {
    Write-Host "Contexte kubectl = '$ctx'. Activez Kubernetes dans Docker Desktop (Settings > Kubernetes)," -ForegroundColor Red
    Write-Host "puis : kubectl config use-context docker-desktop" -ForegroundColor Red
    exit 1
}
if (-not (Test-Path "$root\.env")) { Write-Host "Fichier .env manquant (copier .env.example)" -ForegroundColor Red; exit 1 }

Step "Docker Compose ne doit pas tourner en meme temps (memes ports 4200, 8090, 15672)"
$running = docker ps --format '{{.Names}}' | Where-Object { $_ -like 'minierp-*' }
if ($running) {
    Write-Host "Conteneurs Compose actifs : $($running -join ', ')" -ForegroundColor Yellow
    Write-Host "Arretez-les d'abord : docker compose stop" -ForegroundColor Yellow
    exit 1
}

if ($Build) { Step "Construction des images (docker compose build)"; docker compose build }

Step "Verification des images locales"
$images = 'auth-service','sales-service','purchase-service','inventory-service','analytics-service','einvoice-service','api-gateway','frontend'
foreach ($i in $images) {
    if (-not (docker images -q "minierp/${i}:1.0.0")) { Write-Host "Image minierp/${i}:1.0.0 absente : relancez avec -Build" -ForegroundColor Red; exit 1 }
}

Step "Espace de noms, secret (depuis .env) et script d'initialisation de PostgreSQL"
kubectl apply -f "$k8s\00-namespace.yaml"
kubectl -n minierp create secret generic minierp-env --from-env-file="$root\.env" --dry-run=client -o yaml | kubectl apply -f -
kubectl -n minierp create configmap postgres-init --from-file="01-init.sh=$root\docker\postgres-init.sh" --dry-run=client -o yaml | kubectl apply -f -

Step "Deploiement des manifestes"
Get-ChildItem "$k8s\*.yaml" | Sort-Object Name | ForEach-Object { kubectl apply -f $_.FullName }

Step "Attente du demarrage (2 a 5 minutes)"
kubectl -n minierp rollout status statefulset/postgres --timeout=300s
kubectl -n minierp rollout status statefulset/rabbitmq --timeout=300s
foreach ($d in 'auth-service','inventory-service','einvoice-service','analytics-service','sales-service','purchase-service','api-gateway','frontend') {
    kubectl -n minierp rollout status "deployment/$d" --timeout=420s
}

Step "Etat"
kubectl -n minierp get pods,svc
Write-Host "`nERP        : http://localhost:4200" -ForegroundColor Green
Write-Host "Boutique   : http://localhost:4200/boutique" -ForegroundColor Green
Write-Host "Gateway    : http://localhost:8090/swagger-ui.html" -ForegroundColor Green
Write-Host "RabbitMQ   : http://localhost:15672" -ForegroundColor Green
Write-Host "Arreter    : powershell -ExecutionPolicy Bypass -File k8s\stop.ps1" -ForegroundColor Green

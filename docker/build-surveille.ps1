# Lance "docker compose up -d --build" et l'arrête si le disque C: descend sous 1,2 Go.
# Ne supprime rien : il arrête seulement la construction de MiniERP.
Set-Location (Split-Path $PSScriptRoot -Parent)
$log = 'docker-build.log'
$p = Start-Process docker -ArgumentList 'compose','up','-d','--build' -NoNewWindow -PassThru `
     -RedirectStandardOutput $log -RedirectStandardError 'docker-build.err.log'
while (-not $p.HasExited) {
    Start-Sleep 5
    $free = (Get-PSDrive C).Free / 1GB
    if ($free -lt 1.2) {
        Stop-Process -Id $p.Id -Force
        Add-Content $log ("ARRET : disque presque plein ({0:N2} Go libres)" -f $free)
        break
    }
}
Add-Content $log ("FIN, code = {0}" -f $p.ExitCode)

# Test de bout en bout du Suivi 2 : appels réels REST -> gRPC et REST -> SOAP, SOAP Fault.
# Usage : powershell -ExecutionPolicy Bypass -File docs\test-suivi2.ps1   (services démarrés, .env rempli)
$ErrorActionPreference = 'Stop'
$gw = 'http://localhost:8090/api/v1'
$envFile = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'
$cfg = @{}; Get-Content $envFile | ? { $_ -match '^\s*([A-Z_]+)=(.*)$' } | % { $cfg[$Matches[1]] = $Matches[2] }
$run = Get-Date -Format 'HHmmss'
function Call($method, $url, $body) {
    $params = @{ Method = $method; Uri = $url; Headers = $script:H; ContentType = 'application/json; charset=utf-8'; UseBasicParsing = $true }
    if ($body) { $params.Body = [Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Depth 6)) }
    try {
        $r = Invoke-WebRequest @params
        return @{ code = [int]$r.StatusCode; body = ($r.Content | ConvertFrom-Json) }
    } catch {
        $resp = $_.Exception.Response
        $stream = $resp.GetResponseStream(); $stream.Position = 0
        $txt = (New-Object IO.StreamReader($stream)).ReadToEnd()
        return @{ code = [int]$resp.StatusCode; body = ($txt | ConvertFrom-Json) }
    }
}
function Check($label, $ok) { if ($ok) { Write-Host "  [OK]    $label" -ForegroundColor Green } else { Write-Host "  [ECHEC] $label" -ForegroundColor Red; $script:fail++ } }
$fail = 0

Write-Host "1. Connexion ADMIN"
$tok = (Invoke-RestMethod -Method Post "$gw/auth/login" -ContentType 'application/json' -Body (@{ email = $cfg.ADMIN_EMAIL; password = $cfg.ADMIN_PASSWORD } | ConvertTo-Json)).accessToken
$H = @{ Authorization = "Bearer $tok" }

Write-Host "2. Catalogue : produit avec stock 5, seuil d'alerte 3"
$cat = (Call Post "$gw/categories" @{ name = "Test S2 $run" }).body
$p = (Call Post "$gw/products" @{ sku = "S2-$run"; name = "Souris Suivi2"; price = 20; costPrice = 12; stockQuantity = 5; minStockLevel = 3; categoryId = $cat.id }).body
$c = (Call Post "$gw/clients" @{ name = "Client S2 $run"; email = "s2$run@test.tn"; fiscalNumber = '1234567A/M/000' }).body
$bad = (Call Post "$gw/clients" @{ name = "Client matricule faux $run"; email = "bad$run@test.tn"; fiscalNumber = 'ABC123' }).body

Write-Host "3. Vente de 2 (sans prix : repris du catalogue par gRPC GetProduct)"
$v = Call Post "$gw/sales" @{ clientId = $c.id; items = @(@{ productId = $p.id; quantity = 2 }) }
Check "201 Created" ($v.code -eq 201)
Check "prix repris du catalogue (40 HT)" ($v.body.totalHt -eq 40)
Check "facture déclarée en SOAP ($($v.body.declarationNumber))" ($v.body.fiscalStatus -eq 'DECLAREE')
$stock = (Call Get "$gw/products/$($p.id)").body
Check "stock baissé par gRPC ReserveStock : 5 -> $($stock.stockQuantity)" ($stock.stockQuantity -eq 3)
Check "produit passé en stock bas" ($stock.lowStock -eq $true)

Write-Host "4. Vente de 10 : stock insuffisant"
$r = Call Post "$gw/sales" @{ clientId = $c.id; items = @(@{ productId = $p.id; quantity = 10 }) }
Check "409 (gRPC FAILED_PRECONDITION) : $($r.body.message)" ($r.code -eq 409)
$r = Call Post "$gw/sales" @{ clientId = $c.id; items = @(@{ productId = 999999; quantity = 1 }) }
Check "404 produit inconnu (gRPC NOT_FOUND)" ($r.code -eq 404)

Write-Host "5. Client au matricule invalide : SOAP Fault"
$r = Call Post "$gw/sales" @{ clientId = $bad.id; items = @(@{ productId = $p.id; quantity = 1 }) }
Check "vente créée mais facture REJETEE : $($r.body.fiscalMessage)" ($r.code -eq 201 -and $r.body.fiscalStatus -eq 'REJETEE')

Write-Host "6. Annulation de la première vente : remise en stock (gRPC AddStock)"
$before = (Call Get "$gw/products/$($p.id)").body.stockQuantity
$a = Call Patch "$gw/sales/$($v.body.id)/cancel"
$after = (Call Get "$gw/products/$($p.id)").body.stockQuantity
Check "stock $before -> $after (+2)" ($a.code -eq 200 -and $after -eq $before + 2)

Write-Host "7. Commande fournisseur de 20, réception : gRPC AddStock"
$s = (Call Post "$gw/suppliers" @{ name = "Fournisseur S2 $run"; email = "f$run@test.tn" }).body
$po = (Call Post "$gw/purchases" @{ supplierId = $s.id; items = @(@{ productId = $p.id; productName = 'Souris Suivi2'; quantity = 20; unitCost = 12 }) }).body
$before = (Call Get "$gw/products/$($p.id)").body.stockQuantity
$rc = Call Patch "$gw/purchases/$($po.id)/receive"
$after = (Call Get "$gw/products/$($p.id)").body.stockQuantity
Check "commande RECUE, stock $before -> $after (+20)" ($rc.body.status -eq 'RECUE' -and $after -eq $before + 20)

Write-Host "8. SOAP direct (einvoice-service)"
$soap = { param($body) try { (Invoke-WebRequest -Method Post 'http://localhost:8096/ws' -ContentType 'text/xml; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) -UseBasicParsing).Content } catch { $st = $_.Exception.Response.GetResponseStream(); $st.Position = 0; (New-Object IO.StreamReader($st)).ReadToEnd() } }
$env1 = '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:e="http://minierp.tn/einvoice"><soapenv:Body>'
$env2 = '</soapenv:Body></soapenv:Envelope>'
$x = & $soap ($env1 + '<e:CalculerTaxesRequest><e:montantHT>100.000</e:montantHT></e:CalculerTaxesRequest>' + $env2)
Check "CalculerTaxes(100) -> TTC 120" ($x -match 'montantTTC>120')
$x = & $soap ($env1 + '<e:CalculerTaxesRequest><e:montantHT>-5</e:montantHT></e:CalculerTaxesRequest>' + $env2)
Check "SOAP Fault MONTANT_NEGATIF" ($x -match 'Fault' -and $x -match 'MONTANT_NEGATIF')
$x = & $soap ($env1 + '<e:ConsulterDeclarationRequest><e:numeroDeclaration>DECL-0000</e:numeroDeclaration></e:ConsulterDeclarationRequest>' + $env2)
Check "SOAP Fault INCONNUE" ($x -match 'Fault' -and $x -match 'INCONNUE')
$x = & $soap ($env1 + "<e:ConsulterDeclarationRequest><e:numeroDeclaration>$($v.body.declarationNumber)</e:numeroDeclaration></e:ConsulterDeclarationRequest>" + $env2)
Check "ConsulterDeclaration $($v.body.declarationNumber) -> ACCEPTEE" ($x -match 'ACCEPTEE')

Write-Host ""
if ($fail -eq 0) { Write-Host "TOUS LES TESTS SONT PASSES" -ForegroundColor Green } else { Write-Host "$fail test(s) en échec" -ForegroundColor Red }

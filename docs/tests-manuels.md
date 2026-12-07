# Tests manuels — MiniERP Cloud

Tous les appels passent par la gateway `http://localhost:8090` sauf gRPC (9094, 9095) et SOAP (8096).
Prérequis : services démarrés (`docker compose up -d --build` ou `start-all.ps1`), fichier `.env` rempli.

## 1. Postman / Newman

| Collection | Contenu |
|---|---|
| `MiniERP-Suivi1` | Santé, OpenAPI, authentification, CRUD REST, erreurs 400/401/403/404/409 |
| `MiniERP-Suivi2` | gRPC (inventory, analytics), SOAP + SOAP Fault, appels réels entre services ([guide](guide-postman-suivi2.md)) |
| `MiniERP-IA` | Prévision, anomalies, synthèse, données de démonstration |
| `MiniERP-Boutique` | Parcours client : catalogue public, inscription, commande, historique, isolation, annulation, 403 sur l'ERP |

```powershell
copy postman\MiniERP-local.postman_environment.example.json postman\MiniERP-local.postman_environment.json
# remplir adminEmail / adminPassword (mêmes valeurs que .env), puis :
npx newman run postman/MiniERP-Boutique.postman_collection.json -e postman/MiniERP-local.postman_environment.json
```

## 2. gRPC avec grpcurl (reflection activée)

```bash
grpcurl -plaintext localhost:9094 list                                    # services exposés
grpcurl -plaintext -d '{"product_id": 1}' localhost:9094 inventory.v1.InventoryService/GetProduct
grpcurl -plaintext -d '{"sale_reference":"DEMO-1","lines":[{"product_id":1,"quantity":2}]}' \
        localhost:9094 inventory.v1.InventoryService/ReserveStock
grpcurl -plaintext -d '{"sale_reference":"DEMO-2","lines":[{"product_id":1,"quantity":9999}]}' \
        localhost:9094 inventory.v1.InventoryService/ReserveStock            # FAILED_PRECONDITION
grpcurl -plaintext -d '{}' localhost:9094 inventory.v1.InventoryService/WatchLowStock   # flux : laisser ouvert

grpcurl -plaintext -d '{}' localhost:9095 analytics.v1.AnalyticsService/GetSalesReport
grpcurl -plaintext -d '{}' localhost:9095 analytics.v1.AnalyticsService/StreamDailySales  # flux : faire une vente
grpcurl -plaintext -d '{"horizon_days": 7}' localhost:9095 analytics.v1.AnalyticsService/ForecastSales
grpcurl -plaintext -d '{"cover_days": 14}' localhost:9095 analytics.v1.AnalyticsService/SuggestRestock
grpcurl -plaintext -d '{"product_id": 1}' localhost:9095 analytics.v1.AnalyticsService/RecommendProducts
```

## 3. SOAP (curl)

```bash
curl http://localhost:8096/ws/einvoice.wsdl
curl -s -H "Content-Type: text/xml" http://localhost:8096/ws -d '
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:e="http://minierp.tn/einvoice">
  <soapenv:Body><e:CalculerTaxesRequest><e:montantHT>100.000</e:montantHT></e:CalculerTaxesRequest></soapenv:Body>
</soapenv:Envelope>'
```

SOAP Fault : `DeclarerFacture` avec `matriculeFiscalVendeur` = `123` (MATRICULE_INVALIDE), deux fois le même
`numeroFacture` (DEJA_DECLAREE), `ConsulterDeclaration` d'un numéro inconnu (INCONNUE).

## 4. Temps réel (SSE)

```bash
TOKEN=...   # accessToken d'un ADMIN ou MANAGER
curl -N -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/products/low-stock/stream
curl -N -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/analytics/daily/stream
```

Faire une vente (caisse ou boutique) : un nouvel événement `daily` arrive, et `low-stock` si un produit passe sous son seuil.

## 5. Résilience (Resilience4j)

```powershell
docker compose stop einvoice-service     # plateforme fiscale en panne
# faire une vente : 201, fiscalStatus = EN_ATTENTE_DECLARATION (retries puis circuit ouvert)
curl http://localhost:8092/actuator/health   # circuitBreakers.einvoice : OPEN après quelques échecs
docker compose start einvoice-service
# relancer la déclaration : PATCH /api/v1/sales/{id}/declare  -> DECLAREE
```

Même principe pour `analytics-service` : la vente est enregistrée, la statistique est perdue (journalisée).

## 6. Tests automatisés

`mvn test` à la racine : unitaires, MockMvc (sales, purchase, auth, catalogue), gRPC in-process (inventory, analytics),
SOAP `MockWebServiceClient` (einvoice), règles de la gateway, Testcontainers MySQL (si Docker est disponible).

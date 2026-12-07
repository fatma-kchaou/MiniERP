# Architecture — MiniERP Cloud

## Schéma

```mermaid
flowchart TB
  FE[Front Angular nginx :4200<br/>ERP employés + boutique /boutique] -->|HTTP + JWT, SSE| GW[api-gateway :8090<br/>JWT · rôles · CORS · Swagger]
  GW -->|REST| AU[auth-service :8091<br/>REST · erp_auth]
  GW -->|REST ventes, commandes| SA[sales-service :8092<br/>REST · erp_sales]
  GW -->|REST| PU[purchase-service :8093<br/>REST · erp_purchase]
  GW -->|REST catalogue, SSE alertes| IN[inventory-service :8094 / gRPC :9094<br/>erp_inventory]
  GW -->|REST IA, SSE CA| AN[analytics-service :8095 / gRPC :9095<br/>erp_analytics]
  SA -- "gRPC ReserveStock / AddStock" --> IN
  PU -- "gRPC AddStock" --> IN
  SA -- "gRPC RecordSale (+ lignes)" --> AN
  AN -- "gRPC GetProduct (réappro)" --> IN
  SA -- "SOAP DeclarerFacture" --> EI[einvoice-service SOAP :8096<br/>erp_einvoice]
```

Les appels sortants de sales-service sont protégés par des délais (deadline gRPC, timeouts SOAP) et par Resilience4j
(retry + circuit breaker vers einvoice, circuit breaker vers analytics).

## Découpage et justification des protocoles

| Service | Style | Pourquoi |
|---|---|---|
| auth-service | REST | Appelé par le navigateur via la gateway ; REST/JSON est le standard du web. Rôles ADMIN, MANAGER, CASHIER (employés) et CUSTOMER (boutique). |
| sales-service | REST | Exposé aux clients web et mobiles (caisse, historique) ; documenté OpenAPI. |
| purchase-service | REST | Écrans de gestion (CRUD) simples et faciles à tester. |
| inventory-service | gRPC (+ REST catalogue) | Appels internes très fréquents (chaque vente, chaque achat) : Protobuf + HTTP/2, contrat typé ; streaming des alertes de stock bas. Le catalogue reste en REST pour le front. |
| analytics-service | gRPC | Une écriture par vente + flux continu du chiffre d'affaires (streaming). |
| einvoice-service | SOAP | Simule un partenaire institutionnel hérité au contrat XML/WSDL imposé ; XSD écrit avant le code. |

## Ressources métier

User, Client, Sale (canal POS ou ONLINE = commande de la boutique), SaleItem, Supplier, Purchase, PurchaseItem, Category, Product, SaleRecord, SaleLineRecord, Declaration.

## Données

Une base MySQL par service : `erp_auth`, `erp_sales`, `erp_purchase`, `erp_inventory`, `erp_analytics`, `erp_einvoice`.
Aucune clé étrangère entre services : une vente référence un produit par son `productId` (donnée d'inventory-service).

## Configuration externalisée

- `.env` à la racine (non commité), modèle : `.env.example`.
- Chaque `application.yml` n'utilise que des variables (`${DB_HOST}`, `${JWT_SECRET}`, `${SALES_SERVICE_URL}`…).
- La clé JWT n'existe que dans `.env` ; les comptes initiaux aussi (`ADMIN_EMAIL`, `USER_EMAIL`…).
- Les adresses des services sont des variables : `localhost` en local, noms DNS Docker Compose en conteneur.

## Contrats

| Style | Fichier |
|---|---|
| OpenAPI | généré par springdoc : `/v3/api-docs` de chaque service REST, agrégé sur la gateway |
| gRPC | `inventory-service/src/main/proto/inventory.proto`, `analytics-service/src/main/proto/analytics.proto` |
| SOAP | `einvoice-service/src/main/resources/xsd/einvoice.xsd` → WSDL `/ws/einvoice.wsdl` |

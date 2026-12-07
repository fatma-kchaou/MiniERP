# MiniERP Cloud — ERP commercial à microservices

[![CI](https://github.com/aymenothmen24/Projet_SOA/actions/workflows/ci.yml/badge.svg)](https://github.com/aymenothmen24/Projet_SOA/actions/workflows/ci.yml)

Mini-projet **Architecture SOA et Services Web** (2026).

**Le problème :** un petit commerce tunisien doit vendre en magasin et en ligne, suivre son stock, acheter chez ses
fournisseurs, déclarer chaque facture à la plateforme fiscale (TVA 19 % + timbre 1 DT) et piloter son activité.
Le monolithe miniERP (dossier `backend/`, conservé pour référence) est découpé en **6 microservices + 1 API Gateway**,
chacun avec **sa propre base PostgreSQL**, complétés par un front Angular (ERP employés + **boutique en ligne**) et une
**partie IA** (prévisions en Java + API externe Google Gemini).

| Étape | Contenu |
|---|---|
| Suivi 1 (tag `suivi-1`) | Architecture (≥ 3 services), configuration externalisée, API REST documentées OpenAPI |
| Suivi 2 (tag `suivi-2`) | gRPC (inventory, analytics, dont 2 flux serveur), SOAP + SOAP Fault (einvoice), appels réels entre services |
| Évaluation | Docker Compose + PostgreSQL, résilience (Resilience4j), front Angular, boutique, IA + Gemini, messagerie RabbitMQ, tests, CI |

## Sommaire

[Architecture](#architecture) · [Prérequis](#prérequis) · [Lancer le projet](#lancer-le-projet-docker--une-commande) ·
[Comptes](#comptes-de-connexion) · [URL et ports](#url-et-ports) · [Exemples d'appels](#exemples-dappels) ·
[Rôles](#sécurité-et-rôles-appliqués-par-la-gateway) · [Résilience](#résilience-resilience4j) ·
[RabbitMQ](#messagerie-asynchrone-rabbitmq-bonus) · [IA](#intelligence-artificielle) ·
[Tests](#tests) · [Configuration](#configuration) · [Documentation](#documentation)

## Architecture

```
                         Navigateur (ERP employés + boutique clients)
                                         │  http://localhost:4200  (nginx)
                                         ▼
                        api-gateway :8090  — JWT, rôles, CORS, Swagger agrégé
       ┌──────────────┬──────────────┼───────────────┬────────────────┐
       ▼ REST         ▼ REST         ▼ REST          ▼ REST           ▼ REST
  auth-service   sales-service   purchase-service  inventory-service  analytics-service ──► API Google Gemini
     :8091          :8092           :8093          :8094 / gRPC 9094   :8095 / gRPC 9095     (HTTPS, externe)
                    │  │  │            │                ▲   ▲               ▲
                    │  │  └─ gRPC ReserveStock/AddStock ─┘   │               │
                    │  └──── gRPC RecordSale ─────────────────┼───────────────┘
                    │               └── gRPC AddStock ────────┘   (analytics → inventory : gRPC GetProduct)
                    └── SOAP DeclarerFacture ──► einvoice-service :8096 (plateforme fiscale simulée)

    sales-service ⇢ RabbitMQ (événement VenteCreee, asynchrone) ⇢ analytics-service

    PostgreSQL 16 (un conteneur, une base par service) : erp_auth, erp_sales, erp_purchase,
                                                        erp_inventory, erp_analytics, erp_einvoice
```

| Service | Style | Port(s) | Base | Rôle |
|---|---|---|---|---|
| `api-gateway` | HTTP (Spring Cloud Gateway) | 8090 | — | Point d'entrée unique, vérification JWT, rôles, CORS, Swagger agrégé |
| `auth-service` | REST | 8091 | `erp_auth` | Comptes, rôles (ADMIN, MANAGER, CASHIER, CUSTOMER), jetons JWT |
| `sales-service` | REST + client gRPC/SOAP | 8092 | `erp_sales` | Clients, ventes caisse, commandes en ligne, TVA 19 % + timbre |
| `purchase-service` | REST + client gRPC | 8093 | `erp_purchase` | Fournisseurs, bons de commande, réception |
| `inventory-service` | REST + **gRPC** | 8094 / 9094 | `erp_inventory` | Catalogue, catalogue public de la boutique, stock, alertes |
| `analytics-service` | **gRPC** + REST | 8095 / 9095 | `erp_analytics` | Statistiques, CA en direct, IA, assistant Gemini |
| `einvoice-service` | **SOAP** | 8096 | `erp_einvoice` | Plateforme fiscale simulée (XSD → WSDL, SOAP Fault) |
| `frontend/` | Angular 21 + nginx | 4200 | — | ERP (employés) + boutique `/boutique` (clients) |

**Pourquoi ces protocoles :** REST pour le navigateur et la boutique (HTTP/JSON, OpenAPI) ; gRPC pour les échanges
internes fréquents et le temps réel (contrat `.proto`, binaire, flux serveur `WatchLowStock` et `StreamDailySales`) ;
SOAP pour l'interopérabilité avec un partenaire fiscal (contrat XSD imposé, WSDL, SOAP Fault).
Détails : [docs/architecture.md](docs/architecture.md).

**Appels réels entre services :**

| Appelant → appelé | Protocole | Quand |
|---|---|---|
| sales → inventory | gRPC `ReserveStock` / `AddStock` | vente ou commande (stock réservé) / annulation (stock rendu) |
| sales → analytics | gRPC `RecordSale` | après chaque vente |
| sales → einvoice | SOAP `DeclarerFacture` (WebServiceTemplate) | déclaration fiscale de chaque facture |
| purchase → inventory | gRPC `AddStock` | réception d'un bon de commande |
| analytics → inventory | gRPC `GetProduct` | suggestions de réapprovisionnement |
| analytics → Google Gemini | REST HTTPS (API externe) | analyse, conseils et assistant IA |
| sales ⇢ analytics | **RabbitMQ** (asynchrone) événement `VenteCreee` | après chaque vente : notification client, journal d'événements |

## Prérequis

- **Docker Desktop** (ou Docker Engine + Compose v2), environ 4 Go de RAM libres et 5 Go de disque.
- C'est tout pour lancer le projet. Pour développer sans Docker : Java 17, Maven 3.9, Node 22 et PostgreSQL 16.
- Facultatif : Postman (REST, gRPC, SOAP), `grpcurl`, `curl`.

## Lancer le projet (Docker, une commande)

```powershell
# 1. Créer le fichier de configuration (une seule fois) puis le remplir
copy .env.example .env        # Linux / macOS : cp .env.example .env
#    à remplir : JWT_SECRET, ADMIN_EMAIL/ADMIN_PASSWORD, USER_EMAIL/USER_PASSWORD,
#                DOCKER_DB_ROOT_PASSWORD, DOCKER_DB_PASSWORD, RABBITMQ_PASSWORD, (facultatif) GEMINI_API_KEY

# 2. Tout construire et démarrer : PostgreSQL + RabbitMQ + 7 services + front
docker compose up -d --build

# 3. Vérifier (1 à 2 minutes) : chaque service doit être « healthy »
docker compose ps
```

| Action | Commande |
|---|---|
| Voir les logs d'un service | `docker compose logs -f sales-service` |
| Arrêter (les données sont gardées) | `docker compose stop` |
| Redémarrer | `docker compose up -d` |
| Reconstruire après une modification du code | `docker compose up -d --build <service>` |
| Tout effacer, **y compris la base** | `docker compose down -v` |

- PostgreSQL est créé au premier démarrage par [docker/postgres-init.sh](docker/postgres-init.sh) : 6 bases
  et un utilisateur applicatif (les services ne se connectent pas avec le compte `postgres`).
- PostgreSQL est exposé sur le port **5433** de la machine (pour ne pas gêner un PostgreSQL local sur 5432).
- Ordre de démarrage garanti par les healthchecks : PostgreSQL → services → gateway → front.
- Au premier démarrage, un catalogue de démonstration (produits et catégories) est créé si la base est vide.
- Détails Docker : [docs/docker.md](docs/docker.md).

## Comptes de connexion

Les comptes employés sont créés au premier démarrage d'auth-service à partir de `.env`
(les valeurs ne sont jamais écrites dans le code ni dans le dépôt) :

| Compte | Variables `.env` | Rôle | Où se connecter |
|---|---|---|---|
| Administrateur | `ADMIN_EMAIL` / `ADMIN_PASSWORD` | ADMIN | http://localhost:4200 |
| Caissier | `USER_EMAIL` / `USER_PASSWORD` | CASHIER | http://localhost:4200 |
| Manager, autres caissiers | créés par l'ADMIN (page **Utilisateurs**) | MANAGER / CASHIER | http://localhost:4200 |
| Client de la boutique | inscription libre sur la boutique | CUSTOMER | http://localhost:4200/boutique |

## URL et ports

| Quoi | URL / adresse |
|---|---|
| ERP (employés) | http://localhost:4200 |
| Boutique en ligne (clients) | http://localhost:4200/boutique |
| API Gateway (seule entrée REST) | http://localhost:8090/api/v1/... |
| Swagger UI agrégé (tous les services REST) | http://localhost:8090/swagger-ui.html |
| Santé de la gateway | http://localhost:8090/actuator/health (services : `docker compose ps`) |
| WSDL SOAP | http://localhost:8096/ws/einvoice.wsdl |
| gRPC (réflexion activée) | `localhost:9094` (inventory), `localhost:9095` (analytics) |
| PostgreSQL | `localhost:5433` (utilisateur et mot de passe : `.env`) |
| RabbitMQ (interface de gestion) | http://localhost:15672 (`RABBITMQ_USER` / `RABBITMQ_PASSWORD`) |
| Événements reçus par analytics | `GET http://localhost:8090/api/v1/analytics/events` (ADMIN, MANAGER) |
| Contrats | OpenAPI : [docs/openapi](docs/openapi) · gRPC : `*/src/main/proto/*.proto` · SOAP : [einvoice.xsd](einvoice-service/src/main/resources/xsd/einvoice.xsd) |

## Exemples d'appels

Les exemples utilisent PowerShell (Windows). Les mêmes appels existent dans les collections Postman (`postman/`).

**REST — se connecter, puis créer une vente** (stock réservé en gRPC, facture déclarée en SOAP) :

```powershell
$login = Invoke-RestMethod -Method Post http://localhost:8090/api/v1/auth/login `
         -ContentType 'application/json' -Body '{"email":"<ADMIN_EMAIL>","password":"<ADMIN_PASSWORD>"}'
$H = @{ Authorization = "Bearer $($login.accessToken)" }

Invoke-RestMethod http://localhost:8090/api/v1/products -Headers $H                 # catalogue ERP
Invoke-RestMethod -Method Post http://localhost:8090/api/v1/sales -Headers $H `
  -ContentType 'application/json' -Body '{"clientId":1,"items":[{"productId":4,"quantity":2}]}'   # 201 Created
Invoke-RestMethod "http://localhost:8090/api/v1/catalog/products?q=montre"           # boutique : public, sans jeton
```

Codes attendus : `201` vente créée · `400` données invalides · `401` sans jeton · `403` rôle insuffisant ·
`404` produit inconnu (gRPC NOT_FOUND) · `409` stock insuffisant (gRPC FAILED_PRECONDITION).

**gRPC** (avec [grpcurl](https://github.com/fullstorydev/grpcurl), ou l'onglet gRPC de Postman + « server reflection ») :

```bash
grpcurl -plaintext localhost:9094 list                                                     # services exposés
grpcurl -plaintext -d '{"product_id": 1}' localhost:9094 inventory.v1.InventoryService/GetProduct   # unaire
grpcurl -plaintext -d '{}' localhost:9094 inventory.v1.InventoryService/WatchLowStock               # flux serveur
grpcurl -plaintext -d '{"horizon_days": 7, "history_days": 60}' localhost:9095 analytics.v1.AnalyticsService/ForecastSales
```

**SOAP** (calcul des taxes ; un montant négatif renvoie un **SOAP Fault**) :

```powershell
$xml = @'
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ei="http://minierp.tn/einvoice">
  <soapenv:Body><ei:CalculerTaxesRequest><ei:montantHT>100.000</ei:montantHT></ei:CalculerTaxesRequest></soapenv:Body>
</soapenv:Envelope>
'@
Invoke-WebRequest -Method Post http://localhost:8096/ws -ContentType 'text/xml; charset=utf-8' -Body $xml -UseBasicParsing |
  Select-Object -ExpandProperty Content          # TVA 19,000 ; timbre 1,000 ; TTC 120,000
```

**Scénario complet automatique** (vente → gRPC → SOAP, erreurs, réception d'achat) :
`powershell -ExecutionPolicy Bypass -File docs\test-suivi2.ps1` — il crée ses propres données de test (« S2 … »).

## Boutique en ligne (rôle CUSTOMER)

| Page | Description |
|---|---|
| `/boutique` | Accueil : bannières, meilleures offres, catégories, nouveautés |
| `/boutique/catalogue` | Recherche (début des mots du nom ou de la catégorie ; description et SKU dès 3 lettres), filtre par catégorie, tri, pagination |
| `/boutique/produit/:id` | Fiche produit, quantité, « souvent achetés ensemble » (IA), produits similaires |
| `/boutique/panier` | Panier conservé dans le navigateur |
| `/boutique/connexion`, `/inscription` | Comptes clients (rôle CUSTOMER) |
| `/boutique/commande` | Livraison, validation : stock réservé (gRPC), statistiques (gRPC), facture déclarée (SOAP) |
| `/boutique/mes-commandes` | Historique et annulation (stock rendu en gRPC) |

Une commande en ligne est confirmée automatiquement (aucune action du caissier) et apparaît dans **Ventes et factures**.
API : `GET /api/v1/catalog/products|categories` (public ; le stock exact n'est jamais renvoyé),
`POST /api/v1/orders`, `GET /api/v1/orders/me`, `PATCH /api/v1/orders/{id}/cancel` (CUSTOMER).

## Sécurité et rôles (appliqués par la gateway)

| Routes | Accès |
|---|---|
| `/api/v1/auth/login`, `/register`, `/refresh` ; `GET /catalog/**`, `GET /recommendations/**` | Public |
| `/api/v1/orders/**`, `/auth/me` | CUSTOMER (un client n'accède à rien d'autre : 403) |
| `/api/v1/users/**`, modification de `/company`, `/analytics/ai/demo-data` | ADMIN |
| `/api/v1/suppliers/**`, `/purchases/**`, `/analytics/**` (statistiques, IA, assistant) | ADMIN, MANAGER |
| `POST/PUT/DELETE /api/v1/products/**`, `/categories/**` | ADMIN, MANAGER |
| Lecture du catalogue ERP, `/clients/**`, `/sales/**` | Employés connectés (dont CASHIER) |

Sans jeton : **401**. Rôle insuffisant : **403**. La gateway transmet l'identité aux services (`X-User-Email`,
`X-User-Role`) et supprime ces en-têtes s'ils viennent du client.

## Résilience (Resilience4j)

| Appel | Protection | Si le service appelé tombe |
|---|---|---|
| sales → einvoice (SOAP) | timeouts connexion/lecture, **retry** 3 essais avec backoff exponentiel, **circuit breaker** | la vente est enregistrée avec le statut `EN_ATTENTE_DECLARATION`, relançable par `PATCH /api/v1/sales/{id}/declare` (un SOAP Fault métier n'est ni réessayé ni compté comme panne) |
| sales → analytics (gRPC) | deadline 1 s + circuit breaker | la vente passe quand même, l'erreur est journalisée |
| sales/purchase → inventory (gRPC) | deadline 2 s | stock insuffisant → 409 ; service indisponible → 503 (la vente n'est pas créée) |
| analytics → Gemini (HTTPS) | timeout 8 s + circuit breaker | réponse calculée par des règles locales (`source: "REGLES"`) |

**Démontrer une panne :**

```powershell
docker compose stop einvoice-service     # faire une vente : elle passe, facture « En attente »
# état des circuit breakers de sales-service (« einvoice » passe à OPEN après quelques échecs) :
docker compose exec sales-service wget -qO- http://localhost:8092/actuator/health
docker compose start einvoice-service    # relancer la déclaration : facture « Déclarée »
```

## Messagerie asynchrone (RabbitMQ, bonus)

Les appels **directs** (gRPC, SOAP) servent quand on a besoin de la réponse tout de suite (le stock suffit-il ?
la facture est-elle acceptée ?). Pour **annoncer** qu'une vente a eu lieu, sales-service passe par **RabbitMQ**
(publish/subscribe) : il dépose l'événement et continue, sans savoir qui le lit.

```
sales-service ──publie « VenteCreee »──► exchange minierp.events (topic) ──vente.creee──► file analytics.ventes
   (après le commit de la vente,                                                              │
    dans un fil séparé)                                                                       ▼
                                                        analytics-service : notification client (e-mail simulé)
                                                        + journal  GET /api/v1/analytics/events
```

| Propriété | Comment |
|---|---|
| Découplage | sales-service ne connaît pas les abonnés ; on peut en ajouter sans le modifier |
| Aucune perte si l'abonné tombe | file et messages **durables** : ils attendent dans RabbitMQ et sont traités au redémarrage |
| La caisse n'attend jamais | publication asynchrone, délai de connexion 2 s ; RabbitMQ en panne → vente valide, erreur journalisée |
| Pas de doublon | chaque événement a un `eventId` ; un message livré deux fois n'est traité qu'une fois (idempotence) |
| Pas de boucle infinie | 3 essais espacés (1 s, 2 s) puis abandon d'un message illisible |

**Démontrer la file d'attente (2 minutes) :**

```powershell
docker compose stop analytics-service     # l'abonné tombe
#   faire une vente (caisse ou boutique) : elle passe normalement
#   http://localhost:15672 → Queues → analytics.ventes : 1 message « Ready » en attente
docker compose start analytics-service    # le message est lu au redémarrage
docker compose logs analytics-service | Select-String "E-mail simulé"
```

Interface RabbitMQ : http://localhost:15672 (identifiants `RABBITMQ_USER` / `RABBITMQ_PASSWORD` du `.env`).
Code : `sales-service/.../event/SaleEventPublisher.java`, `analytics-service/.../event/SaleEventListener.java`.

## Intelligence artificielle

Deux niveaux, tous deux dans **analytics-service** (rôles ADMIN et MANAGER) :

1. **Modèles codés en Java** (sans dépendance externe) : prévision du chiffre d'affaires (régression linéaire ×
   saisonnalité hebdomadaire, intervalle à 95 %, backtest), détection d'anomalies (score z robuste),
   réapprovisionnement, « souvent achetés ensemble ». REST `/api/v1/analytics/ai/*` et gRPC `ForecastSales`, `DetectAnomalies`.
2. **API externe Google Gemini** : Java calcule les chiffres, Gemini rédige.
   - `GET /api/v1/analytics/ai/advice?history=30` : analyse et 3 conseils ;
   - `POST /api/v1/analytics/ai/chat` `{"question": "..."}` : **assistant MiniERP AI** (bouton ✨ à droite de l'ERP),
     qui répond avec les chiffres réels (ventes, prévision, anomalies, stock à réapprovisionner).

   Activer Gemini : créer une clé gratuite sur https://aistudio.google.com/apikey, la mettre dans `.env`
   (`GEMINI_API_KEY=...`), puis `docker compose up -d analytics-service`. Sans clé, tout fonctionne en mode règles.
   Seuls des chiffres agrégés et des noms de produits sont envoyés à Google (aucun client, aucune facture).

Données de démonstration : `POST /api/v1/analytics/ai/demo-data?days=90` (ADMIN) ; suppression : `DELETE` sur la même route.
Détails : [docs/ia-analytics.md](docs/ia-analytics.md).

## Temps réel

Les flux gRPC serveur sont relayés au navigateur en **Server-Sent Events** (tableau de bord ERP) :
`GET /api/v1/products/low-stock/stream` (WatchLowStock) et `GET /api/v1/analytics/daily/stream` (StreamDailySales),
plus `GET /api/v1/analytics/report?from=&to=` pour le rapport TVA.

## Tests

| Niveau | Où | Commande |
|---|---|---|
| Unitaires + intégration : REST (MockMvc), gRPC (serveur de test), SOAP (`MockWebServiceClient`), base H2 | chaque service | `mvn test` à la racine |
| PostgreSQL réel (Testcontainers, bonus) | `purchase-service` | lancé automatiquement si Docker est disponible (CI) |
| Front | `frontend/` | `npx ng build` |
| Manuels | `postman/` | Runner Postman ou `npx newman run postman/<collection>.json -e postman/MiniERP-local.postman_environment.json` |

Collections Postman : `MiniERP-Suivi1` (REST), `MiniERP-Suivi2` (gRPC, SOAP, appels entre services), `MiniERP-IA`,
`MiniERP-Boutique` (parcours client). Guide : [docs/tests-manuels.md](docs/tests-manuels.md).
La CI GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) compile et teste tout à chaque push.

## Conventions REST

- Versionnement `/api/v1`, ressources au pluriel, verbes HTTP standard, `PATCH` pour les actions (`/cancel`, `/receive`).
- Codes : `200`, `201` + en-tête `Location`, `204`, `400` (validation, détail par champ), `401`, `403`, `404`, `409`, `503`.
- Erreurs centralisées par `@RestControllerAdvice`, format unique :
  `{ "timestamp", "status", "error", "message", "path", "fieldErrors" }`.

## Configuration

Toute la configuration est **externalisée** : aucun mot de passe ni clé n'est écrit dans le code.
`.env` (non commité, modèle : [.env.example](.env.example)) est lu par Docker Compose et par chaque service
(`spring.config.import`) ; les `application.yml` n'utilisent que des `${VARIABLES}`.

| Variable | Rôle |
|---|---|
| `JWT_SECRET` | Clé Base64 (≥ 32 octets) partagée par auth-service et la gateway |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD`, `USER_EMAIL` / `USER_PASSWORD` | Comptes ADMIN et CASHIER créés au premier démarrage |
| `DOCKER_DB_ROOT_PASSWORD`, `DOCKER_DB_USERNAME`, `DOCKER_DB_PASSWORD`, `DOCKER_DB_HOST_PORT` | PostgreSQL du conteneur (port hôte 5433 par défaut) |
| `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL utilisé sans Docker |
| `FISCAL_VAT_RATE`, `FISCAL_STAMP_DUTY` | TVA (0,19) et timbre fiscal (1,000 DT) |
| `INVENTORY_GRPC_DEADLINE_MS`, `ANALYTICS_GRPC_DEADLINE_MS`, `EINVOICE_TIMEOUT_MS` | Délais maximum des appels sortants |
| `EINVOICE_RETRY_ATTEMPTS`, `EINVOICE_CB_*` | Retry et circuit breaker vers la plateforme fiscale |
| `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_TIMEOUT_MS` | API externe Gemini (vide = mode règles) |
| `RABBITMQ_USER`, `RABBITMQ_PASSWORD` (+ `RABBITMQ_HOST`, `RABBITMQ_PORT` sans Docker) | Broker de messages RabbitMQ |
| `COMPANY_*` | Identité de l'entreprise affichée sur les factures |

## Lancer sans Docker (développement)

```powershell
# 1. Base : soit le conteneur PostgreSQL seul (port 5433) ...
docker compose up -d postgres            # puis dans .env : DB_PORT=5433, DB_USERNAME/DB_PASSWORD = DOCKER_DB_*
#    ... soit un PostgreSQL 16 local (port 5432) initialisé avec docker/postgres-init.sql
# 2. Compiler et lancer les 7 services (une fenêtre par service)
powershell -ExecutionPolicy Bypass -File .\start-all.ps1
# 3. Front
cd frontend; npm install; npx ng serve     # http://localhost:4200
# Arrêter les services
powershell -ExecutionPolicy Bypass -File .\stop-all.ps1
```

## Kubernetes (bonus)

La même application peut être orchestrée par **Kubernetes** (celui intégré à Docker Desktop) : un Deployment + un
Service par microservice, StatefulSets avec volumes pour PostgreSQL et RabbitMQ, Secret créé depuis `.env`, sondes
startup/readiness/liveness, redémarrage automatique et mise à l'échelle (`kubectl scale`, HPA optionnel).

```powershell
docker compose stop                                              # mêmes ports : un seul des deux à la fois
powershell -ExecutionPolicy Bypass -File k8s\deploy.ps1          # Docker Desktop > Settings > Kubernetes activé
kubectl -n minierp get pods,svc
```

Détails, correspondance Compose → Kubernetes et scénarios de démonstration : [k8s/README.md](k8s/README.md).

## Documentation

[Architecture](docs/architecture.md) · [Docker](docs/docker.md) · [IA analytics](docs/ia-analytics.md) ·
[Tests manuels](docs/tests-manuels.md) · [Scénario de démo](docs/demo.md) · [Brouillon du rapport](docs/rapport.md)

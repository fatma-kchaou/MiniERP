# Rapport — MiniERP Cloud

*Mini-projet Architecture SOA et Services Web — 2026. Équipe : Membre 1 (auth-service + api-gateway), Membre 2 (sales-service),
Membre 3 (purchase-service), Membre 4 (inventory-service), Membre 5 (einvoice-service), Membre 6 (analytics-service + DevOps).
À illustrer (captures) et exporter en PDF (8 à 12 pages).*

## 1. Problème traité

Une PME commerciale tunisienne vend en magasin et en ligne, achète auprès de ses fournisseurs, suit son stock et doit
**déclarer chaque facture** à une plateforme fiscale (TVA 19 %, timbre fiscal 1 DT). Le point de départ est **miniERP**,
une application monolithique (Spring Boot + Angular) : un seul déploiement et une seule base. Une panne ou une montée en
charge d'une partie touche toute l'application, et chaque évolution oblige à tout redéployer.

Objectif : découper ce monolithe en **services autonomes**, chacun avec ses données et un **contrat explicite**,
communiquant par le protocole le plus adapté à chaque échange (REST, gRPC, SOAP, messages), puis l'ouvrir aux clients
avec une **boutique en ligne** et l'enrichir d'une **partie IA**.

## 2. Architecture

Six microservices Spring Boot 3.3 (Java 17), une API Gateway (Spring Cloud Gateway), un front Angular servi par nginx,
une base **PostgreSQL 16** avec une base par service (`erp_auth`, `erp_sales`, `erp_purchase`, `erp_inventory`,
`erp_analytics`, `erp_einvoice`) et un broker **RabbitMQ**. Aucune clé étrangère entre services : une vente référence
un produit par son identifiant et récupère son prix par gRPC.

*(Insérer ici le schéma d'architecture du README.)*

| Service | Responsabilité | Exposé en | Appelle |
|---|---|---|---|
| api-gateway | Entrée unique, JWT, rôles, CORS, Swagger agrégé | HTTP | tous les services REST |
| auth-service | Comptes, rôles, jetons d'accès et de rafraîchissement | REST | — |
| sales-service | Clients, ventes caisse, commandes en ligne, calcul fiscal | REST | inventory (gRPC), analytics (gRPC), einvoice (SOAP), RabbitMQ |
| purchase-service | Fournisseurs, bons de commande, réception | REST | inventory (gRPC) |
| inventory-service | Catalogue, catalogue public, stock, alertes | REST + gRPC | — |
| analytics-service | Statistiques, CA en direct, IA, notifications | gRPC + REST | inventory (gRPC), Google Gemini, RabbitMQ |
| einvoice-service | Plateforme fiscale simulée | SOAP | — |

Les principes du cours (chapitre 2) sont appliqués : **contrat standardisé** (OpenAPI, `.proto`, XSD/WSDL),
**autonomie** (une base par service), **sans état** (JWT, aucune session), **couplage lâche** (la gateway cache la
découpe interne ; les événements découplent l'émetteur du récepteur), **découvrabilité** (Swagger, WSDL, réflexion gRPC,
DNS Docker) et **composabilité** (une vente compose stock, statistiques, fiscalité et notification).

## 3. Choix des protocoles

- **REST/JSON** pour tout ce qui est appelé par le navigateur : standard du web, lisible, facile à documenter
  (OpenAPI/Swagger) et à tester (Postman). Conventions : `/api/v1`, ressources au pluriel, codes HTTP précis
  (201 + `Location`, 400, 401, 403, 404, 409, 503), format d'erreur unique via `@RestControllerAdvice`.
- **gRPC** pour les appels internes fréquents et typés : chaque vente réserve du stock et alimente les statistiques.
  Protobuf + HTTP/2 donnent un contrat strict, un format binaire compact, des **deadlines** par appel et le
  **streaming serveur** (`WatchLowStock` pour les alertes de stock bas, `StreamDailySales` pour le CA du jour).
  Les erreurs métier deviennent des codes gRPC : `FAILED_PRECONDITION` (stock insuffisant), `NOT_FOUND`,
  `INVALID_ARGUMENT`. Le contrat a évolué sans casser les clients : ajout de RPC et de messages, champs retirés en `reserved`.
- **SOAP** pour la plateforme fiscale : elle simule un partenaire institutionnel au contrat XML imposé. Démarche
  **contract-first** : `einvoice.xsd` écrit avant le code, WSDL généré, trois opérations (`DeclarerFacture`,
  `CalculerTaxes`, `ConsulterDeclaration`), refus métier renvoyés en **SOAP Fault** avec un détail typé
  (MATRICULE_INVALIDE, MONTANT_NEGATIF, DEJA_DECLAREE, INCONNUE).
- **Messages asynchrones (RabbitMQ)** pour **annoncer** un fait sans attendre de réponse : l'événement `VenteCreee`
  (voir section 6). On appelle directement un service quand on a besoin de sa réponse tout de suite (le stock
  suffit-il ? la facture est-elle acceptée ?) ; on publie un message quand on veut juste informer.

## 4. Sécurité

auth-service émet des JWT signés (HMAC) contenant l'e-mail et le rôle ; les mots de passe sont hachés en BCrypt.
La **gateway** vérifie chaque jeton, applique les règles par rôle (401 sans jeton, 403 si rôle insuffisant) puis transmet
l'identité aux services (`X-User-Email`, `X-User-Role`) après avoir supprimé ces en-têtes s'ils venaient du client.
Rôles : ADMIN, MANAGER et CASHIER pour les employés, **CUSTOMER** pour la boutique. Un client n'accède qu'au catalogue
public et à ses propres commandes (la commande d'un autre client renvoie 404, sans révéler qu'elle existe).
Aucun secret n'est dans le dépôt : mots de passe de la base et de RabbitMQ, clé JWT et clé Gemini passent par `.env`
(non commité) et des `${VARIABLES}`.

## 5. Appels entre services et résilience

Une vente déclenche, dans l'ordre : `GetProduct` (prix du catalogue), `ReserveStock` (deadline 2 s), l'enregistrement,
`RecordSale` (deadline 1 s, non bloquant), `DeclarerFacture` (SOAP, timeouts de connexion et de lecture) puis la
publication de l'événement `VenteCreee`. Si l'enregistrement échoue après la réservation, le stock est rendu
(compensation `AddStock`).

**Resilience4j** protège les dépendances. Vers la plateforme fiscale : *retry* avec backoff exponentiel (3 essais), puis
*circuit breaker* ; si elle est en panne, la vente est quand même enregistrée avec le statut `EN_ATTENTE_DECLARATION`
et peut être relancée. Un SOAP Fault est une réponse métier : il n'est ni réessayé ni compté comme panne. Les
statistiques ont leur propre circuit breaker et l'appel à Gemini un timeout et un circuit breaker avec repli : leur
indisponibilité n'empêche jamais une vente. L'état des circuits est visible dans `/actuator/health`.

**Panne simulée (démonstration) :** `docker compose stop einvoice-service`, une vente est faite, la facture passe
« En attente » et le circuit s'ouvre ; au redémarrage, la déclaration est relancée et devient « Déclarée ».

## 6. Messagerie asynchrone (RabbitMQ)

Après chaque vente (caisse ou boutique), sales-service publie l'événement **`VenteCreee`** (JSON) dans l'exchange
`minierp.events` avec la clé `vente.creee`. La file durable `analytics.ventes` le livre à analytics-service, qui prépare
la notification du client (e-mail simulé) et l'enregistre dans son journal (`GET /api/v1/analytics/events`).

| Propriété | Mise en œuvre |
|---|---|
| Découplage | sales-service ne connaît pas ses abonnés ; on peut en ajouter sans le modifier |
| Aucune perte | file et messages durables (écrits sur disque), suppression seulement après accusé de réception (*ack*) |
| La caisse n'attend pas | publication après le commit, dans un fil séparé, délai de connexion 2 s |
| Pas de doublon | `eventId` unique ; un message livré deux fois n'est traité qu'une fois (idempotence) |
| Pas de boucle infinie | 3 essais espacés puis abandon d'un message illisible |

**Test réalisé.** Une vente caisse (Société Ben Salah) est reçue en 0,7 s. On arrête ensuite analytics-service : une
cliente commande sur la boutique à 22:20, la commande est confirmée et déclarée, et RabbitMQ affiche 1 message en
attente. Au redémarrage, le message est lu à 22:26 : la notification n'est pas perdue. C'est le **découplage temporel**
du chapitre 6 du cours.

*(Captures : file analytics.ventes avec Ready = 1 ; contenu JSON du message ; réponse de `/analytics/events` avec
`occurredAt` et `receivedAt`.)*

## 7. Boutique en ligne

Le front Angular contient l'ERP (employés) et une boutique publique (`/boutique`) : accueil, catalogue avec recherche
(début des mots du nom ou de la catégorie, et description ou SKU dès 3 lettres), filtre, tri et pagination, fiche
produit, panier conservé dans le navigateur, inscription, commande, confirmation, historique et annulation.
Une commande en ligne est une vente de canal `ONLINE` : elle suit exactement le même chemin qu'une vente caisse
(stock gRPC, statistiques gRPC, facture SOAP, événement RabbitMQ), et les prix sont toujours recalculés à partir du
catalogue — le navigateur ne peut pas imposer un prix. Le catalogue public n'expose jamais le stock exact.

## 8. Intelligence artificielle (analytics-service)

**Modèles codés en Java**, sans dépendance externe et explicables :

- **Prévision** du chiffre d'affaires : tendance par régression linéaire × saisonnalité hebdomadaire, intervalle de
  confiance à 95 %, erreur mesurée par *backtest* sur les 7 derniers jours ;
- **Détection d'anomalies** : score z modifié (médiane et écart absolu médian), corrigé du jour de la semaine ;
- **Réapprovisionnement suggéré** : vitesse de vente × jours à couvrir − stock actuel (lu par gRPC), date de rupture ;
- **Recommandations** « souvent achetés ensemble » à partir des lignes de vente.

**Consommation d'une API externe : Google Gemini.** Java calcule les chiffres, Gemini les rédige :
`GET /ai/advice` (analyse et trois conseils) et l'**assistant MiniERP AI** du front (`POST /ai/chat`), qui répond aux
questions (« Quel est mon chiffre d'affaires ce mois-ci ? ») avec les vrais chiffres de l'ERP. La consigne interdit à
Gemini d'inventer des chiffres ; seules des données agrégées sont envoyées (aucun client ni facture). Sans clé ou en
cas de panne, une réponse par règles est renvoyée (`source: "REGLES"`).

## 9. Temps réel

Les flux gRPC serveur sont relayés au navigateur en **Server-Sent Events** : alertes de stock bas et chiffre d'affaires
du jour, affichés en direct sur le tableau de bord. Comme `EventSource` ne permet pas d'envoyer le jeton, le front lit
le flux avec `fetch` et se reconnecte automatiquement.

## 10. Déploiement cloud-native

Un Dockerfile multi-stage par service (build Maven puis JRE 17 Alpine, utilisateur non root) et pour le front (build
Node puis nginx). `docker compose up -d --build` lance PostgreSQL (script d'initialisation des six bases et d'un
utilisateur applicatif), RabbitMQ, les sept services et le front sur un réseau dédié, avec volumes, healthchecks et
ordre de démarrage (`depends_on: service_healthy`). Les services sont sans état, journalisent sur la sortie standard
et se trouvent par leur nom DNS. Seuls les ports utiles sont publiés (gateway 8090, front 4200, SOAP 8096, gRPC
9094/9095, base 5433, interface RabbitMQ 15672).

### Orchestration Kubernetes (bonus)

La même application est aussi déployée sur **Kubernetes** (cluster kubeadm intégré à Docker Desktop), avec les mêmes
images et sans changer une ligne de code : les noms des Services Kubernetes sont les mêmes que ceux de Docker Compose
(`inventory-service:9094`, `rabbitmq`, `postgres`…). Les manifestes sont dans le dossier `k8s/` et un script
(`k8s/deploy.ps1`) déploie tout en une commande.

| Docker Compose | Kubernetes |
|---|---|
| un service | un **Deployment** (les pods) + un **Service** (nom DNS stable) |
| PostgreSQL, RabbitMQ + volumes | **StatefulSet** + **PersistentVolumeClaim** |
| réseau `minierp-net` | **Namespace** `minierp` |
| `env_file: .env` | **Secret** créé depuis `.env` par le script (aucun secret dans les manifestes) |
| `healthcheck` | sondes **startup**, **readiness** (trafic seulement si prêt) et **liveness** (redémarrage si bloqué) |
| `depends_on: service_healthy` | **initContainers** qui attendent PostgreSQL, RabbitMQ ou inventory |
| `ports` publiés | Services **LoadBalancer** (gateway 8090, front 4200, interface RabbitMQ 15672) |

**Tests réalisés sur le cluster :** les 10 pods démarrent ; une vente passe par gRPC, SOAP et RabbitMQ ; une commande en
ligne est confirmée. Avec analytics réduit à 0 pod (`kubectl scale --replicas=0`), une commande passée à 15:21 attend
dans RabbitMQ et est lue à 15:30, au redémarrage. **Auto-réparation :** un pod sales-service supprimé
(`kubectl delete pod`) est recréé automatiquement par Kubernetes ; **mise à l'échelle :** `kubectl scale
--replicas=2` lance une deuxième instance de sales-service, entre lesquelles le Service répartit les requêtes. Un
HorizontalPodAutoscaler (1 à 3 pods selon le CPU) est fourni en option.

## 11. Tests et qualité

| Type | Outils | Exemples |
|---|---|---|
| Unitaires | JUnit 5, Mockito, AssertJ | calcul fiscal, règles de la gateway, modèles IA, publication et consommation des événements |
| Intégration REST | MockMvc + H2 (mode PostgreSQL) | clients, ventes, commandes en ligne, achats, authentification, catalogue, IA |
| Intégration gRPC | serveur in-process | ReserveStock (tout ou rien), AddStock, WatchLowStock, RecordSale, StreamDailySales |
| Intégration SOAP | MockWebServiceClient | DeclarerFacture, CalculerTaxes, SOAP Fault |
| Base réelle | Testcontainers PostgreSQL | purchase-service |
| API externe | MockRestServiceServer | client Gemini (clé, quota 429, circuit ouvert) |
| Manuels | Postman / Newman, grpcurl, scripts PowerShell | 4 collections, `docs/test-suivi2.ps1` |
| Continue | GitHub Actions | build + tests de tous les services, build du front |
| Orchestration | kubectl sur Kubernetes (Docker Desktop) | panne simulée, auto-réparation, mise à l'échelle |

Plus de 75 tests automatiques, tous au vert (`mvn test` à la racine).

## 12. Difficultés rencontrées

- **Passage de MySQL à PostgreSQL** : PostgreSQL est plus strict sur les types. Une requête « recherche facultative »
  (`:search is null or lower(...)`) provoquait une erreur 500 (`lower(bytea)`) : il a fallu typer explicitement le
  paramètre (`cast(:search as String)`). Les bases ne se créent plus automatiquement : un script d'initialisation crée
  les six bases et un utilisateur applicatif.
- **Premier appel gRPC lent** : l'ouverture du canal HTTP/2 dépassait la deadline de la première vente →
  préchauffage des canaux au démarrage.
- **Contrats dupliqués** : chaque consommateur garde une copie du `.proto` et de l'événement `VenteCreee` ; une copie
  peut prendre du retard sur l'original.
- **Docker sur Windows** : manque d'espace disque pendant les builds, sockets corrompus de Docker Desktop, healthcheck
  du front en échec car `localhost` résolvait en IPv6 alors que nginx n'écoute qu'en IPv4.
- **Flux temps réel** : `EventSource` n'envoie pas d'en-tête `Authorization` ; les tests de flux doivent attendre
  l'abonnement côté serveur avant de publier un événement.
- **Sondes Kubernetes** : la première version surveillait `/actuator/health`, qui passe à 503 quand un circuit breaker
  est ouvert. Pendant la panne simulée d'analytics, Kubernetes jugeait donc sales-service malade et le redémarrait en
  boucle : les commandes échouaient. Correction : sondes dédiées `/actuator/health/liveness` et `/readiness`, qui ne
  dépendent pas des services voisins. Leçon : un service ne doit jamais être déclaré « mort » parce qu'un autre l'est.
- **Messagerie** : publier un événement *avant* le commit pouvait annoncer une vente annulée ensuite → publication
  après le commit. Un message illisible pouvait boucler indéfiniment → nombre d'essais limité.
- *(Ajouter les difficultés d'organisation de l'équipe : répartition, fusion des branches, délais.)*

## 13. Limites

- Pas de transaction distribuée : la cohérence repose sur la compensation et la relance des déclarations.
- Les déclarations « en attente » sont relancées à la main.
- Les statistiques passent encore par un appel gRPC direct : une vente faite pendant une panne d'analytics manque dans
  les statistiques (la notification, elle, passe par RabbitMQ et n'est pas perdue).
- Si RabbitMQ lui-même est en panne au moment d'une vente, l'événement n'est pas publié (la vente reste valide).
- Le panier vit dans le navigateur ; pas de paiement en ligne ni de suivi de livraison ; e-mails simulés.
- La recherche de la boutique tient compte des accents ; pas encore de traçage distribué.
- Kubernetes tourne sur un cluster local à un seul nœud, avec des images locales ; la base Kubernetes est distincte de
  celle de Docker Compose.
- Les modèles IA sont volontairement simples et dépendent du volume d'historique.

## 14. Perspectives

**Court terme (fiabilité)**

- **Statistiques par événements** : faire consommer `VenteCreee` par les statistiques à la place de l'appel gRPC
  `RecordSale`, pour qu'aucune vente ne manque après une panne d'analytics.
- **Outbox transactionnelle** : écrire l'événement dans la base de sales-service dans la même transaction que la vente,
  puis le publier ; ainsi, même une panne de RabbitMQ ne perd aucun événement.
- **Relance automatique** des factures `EN_ATTENTE_DECLARATION` par une tâche planifiée ou une file de messages, et
  file de « lettres mortes » (*dead letter queue*) pour analyser les messages en échec.
- **Gateway plus complète** (chapitre 7 du cours) : limitation du nombre de requêtes (*rate limiting*) et circuit breaker
  avec réponse de repli directement sur la gateway ; intercepteur gRPC de journalisation.

**Moyen terme (exploitation)**

- **Observabilité** : traçage distribué (Micrometer + OpenTelemetry) pour suivre une vente à travers les cinq
  services, métriques Prometheus et tableaux de bord Grafana.
- **Kubernetes en production** : le déploiement actuel tourne sur un cluster local à un nœud. Étapes suivantes :
  registre d'images (GitHub Container Registry), Ingress avec HTTPS à la place des LoadBalancer, metrics-server pour
  activer la mise à l'échelle automatique de sales-service les jours de forte affluence, cluster à plusieurs nœuds et
  déploiement automatique depuis la CI.
- **Registre de contrats** partagé (`.proto`, XSD, événements) avec vérification de compatibilité (`buf breaking`,
  tests de contrat Pact) pour éviter les copies en retard.
- **Saga** pour la commande en ligne (réserver le stock → payer → confirmer, avec annulation à chaque étape).

**Long terme (métier)**

- **Paiement en ligne** (Click to Pay, D17) et **suivi de livraison** pour la boutique ; vrais e-mails et SMS de
  confirmation.
- **Connexion à la vraie plateforme fiscale** (TTN El Fatoora) à la place du service simulé, grâce au contrat SOAP déjà
  respecté.
- **IA plus riche** : prévision par produit croisée avec le stock (« risque de rupture dans N jours »), prise en compte
  des jours fériés, du Ramadan et de la rentrée, modèles saisonniers (Holt-Winters, Prophet) avec plus d'historique.
- **Application mobile** pour les clients et un **BFF** (Backend for Frontend) dédié, si les besoins du mobile et du
  web divergent.

## 15. Conclusion

Ce projet a transformé un monolithe en une application à microservices complète, lancée en une seule commande avec
Docker Compose et également orchestrée par Kubernetes. Nous
avons appris à **découper** un domaine métier en services autonomes, chacun avec ses données et son contrat, et surtout
à **choisir le bon mode d'échange** : REST pour le navigateur, gRPC pour les appels internes rapides et le temps réel,
SOAP pour un partenaire au contrat imposé, et des messages asynchrones pour annoncer un fait sans dépendre de la
disponibilité du destinataire. Les pannes simulées (plateforme fiscale, statistiques) ont montré concrètement l'intérêt
des timeouts, des circuits breakers, de la messagerie et de l'auto-réparation de Kubernetes : **une partie du système
peut tomber sans arrêter la vente.**
*(À compléter par l'équipe : ce que chaque membre retient.)*

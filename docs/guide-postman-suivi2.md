# Tester le Suivi 2 dans Postman (REST, gRPC, SOAP)

Avant de commencer : MySQL (XAMPP) et les 7 services sont démarrés (`start-all.ps1`).

| Service | REST | gRPC | SOAP |
|---|---|---|---|
| api-gateway | 8090 | | |
| purchase-service | 8093 | | |
| inventory-service | 8094 | **9094** | |
| analytics-service | 8095 | **9095** | |
| einvoice-service | | | **8096** (`/ws`) |

---

## 1. Importer la collection (REST + SOAP)

1. Dans Postman : **Ctrl+O** → choisir `postman/MiniERP-Suivi2.postman_collection.json`.
2. En haut à droite, choisir l'environnement **MiniERP local** (le même que pour le Suivi 1).
3. Clic droit sur la collection → **Run collection** → **Run**.
   Toutes les lignes doivent être vertes.

Ce que fait la collection :

- **Dossier 0** : connexion ADMIN et création des données (catégorie, produit avec un stock de 5, deux clients).
- **Dossier 1** : appels REST qui déclenchent de **vrais appels gRPC** entre services.
  - Une vente sans prix → le prix vient du catalogue (gRPC `GetProduct`).
  - Le stock baisse (gRPC `ReserveStock`) et la vente est enregistrée dans les statistiques (gRPC `RecordSale`).
  - Une vente de 10 → erreur **409** (code gRPC `FAILED_PRECONDITION`). Un produit inconnu → erreur **404** (code gRPC `NOT_FOUND`).
  - L'annulation d'une vente et la réception d'une commande remettent du stock (gRPC `AddStock`).
- **Dossier 2** : vente à un client avec un matricule fiscal faux. einvoice-service renvoie un **SOAP Fault**, et la facture est **REJETEE**.
- **Dossier 3** : appels **SOAP directs** (XML) vers einvoice-service : le WSDL, `CalculerTaxes`, `DeclarerFacture`, `ConsulterDeclaration` et 3 SOAP Fault.

Pour regarder une requête SOAP : onglet **Body** → **raw** → **XML**. La réponse est aussi en XML. Pour un SOAP Fault, le statut HTTP est **500**. On y trouve `<faultcode>`, `<faultstring>` et le bloc `<detail><ErreurFiscale>` avec le code de l'erreur.

---

## 2. Tester gRPC dans Postman (onglet gRPC)

Le fichier de collection (format v2.1) ne peut pas contenir de requêtes gRPC. On les crée donc à la main, une seule fois. Ensuite, le bouton **Save** les range dans la collection.

### Créer une requête gRPC

1. **New** → **gRPC**.
2. Dans **Enter URL**, taper : `localhost:9094`. Ne pas écrire `http://`, et laisser le cadenas TLS **désactivé**.
3. Cliquer sur **Select a method** → **Use server reflection**. Postman lit le contrat du serveur tout seul.
   Autre solution : importer le fichier `inventory-service/src/main/proto/inventory.proto`.
4. Choisir la méthode, coller le message JSON dans **Message**, puis cliquer sur **Invoke**.

### inventory-service (`localhost:9094`)

Remplace `1` par l'id de ton produit. Il est visible dans les variables de la collection (`productId`).

**GetProduct** (requête simple, *unary*) :
```json
{ "product_id": 1 }
```

**ReserveStock** (réserve, c'est-à-dire retire, du stock) :
```json
{ "sale_reference": "TEST-POSTMAN", "lines": [ { "product_id": 1, "quantity": 1 } ] }
```

**AddStock** (ajoute du stock) :
```json
{ "purchase_reference": "TEST-POSTMAN", "lines": [ { "product_id": 1, "quantity": 5 } ] }
```

**Tester les codes d'erreur gRPC :**

| Message envoyé | Code attendu |
|---|---|
| `GetProduct` avec `{ "product_id": 999999 }` | `5 NOT_FOUND` |
| `ReserveStock` avec `"quantity": 1000` | `9 FAILED_PRECONDITION` (« Stock insuffisant… ») |
| `ReserveStock` avec `"quantity": 0` | `3 INVALID_ARGUMENT` |

**WatchLowStock** (flux continu, *server streaming*) :
```json
{ "category_id": 0 }
```
Après **Invoke**, la connexion reste ouverte. Postman affiche d'abord les produits déjà en stock bas. Puis, sans fermer cet onglet, lance la requête **« Vente de 2 SANS prix »** de la collection. Une nouvelle alerte arrive toute seule dans le flux. Clique sur **Cancel** pour fermer le flux.

### analytics-service (`localhost:9095`)

**GetSalesReport** (requête simple, *unary*) :
```json
{ "from_date": "2026-11-01", "to_date": "2026-11-30" }
```

**StreamDailySales** (flux continu, *server streaming*) :
```json
{ "date": "" }
```
Une date vide veut dire « aujourd'hui ». Le total du jour s'affiche, et une nouvelle ligne arrive à chaque nouvelle vente.

Erreur à tester : `GetSalesReport` avec `{ "from_date": "23/11/2026", "to_date": "x" }` doit renvoyer `3 INVALID_ARGUMENT`.

### Le délai maximum (deadline)

Le délai est réglé côté client, dans sales-service et purchase-service (`INVENTORY_GRPC_DEADLINE_MS=2000` dans `.env`). Pour le voir : arrête inventory-service, puis lance une vente dans Postman. La réponse est **503**, avec un message clair. Si le service est trop lent, la réponse est **504** (`DEADLINE_EXCEEDED`).

---

## 3. Résumé pour l'oral

| Demande du Suivi 2 | Où le montrer dans Postman |
|---|---|
| gRPC unary | onglet gRPC : `GetProduct`, `ReserveStock`, `GetSalesReport` |
| gRPC streaming | onglet gRPC : `WatchLowStock`, `StreamDailySales` |
| Codes d'erreur gRPC | `NOT_FOUND`, `FAILED_PRECONDITION`, `INVALID_ARGUMENT` |
| SOAP (≥ 2 opérations) | dossier 3 : `CalculerTaxes`, `DeclarerFacture`, `ConsulterDeclaration` |
| SOAP Fault | dossier 3 : `MONTANT_NEGATIF`, `MATRICULE_INVALIDE`, `INCONNUE` |
| Vrais appels entre services (2 protocoles) | dossiers 1 et 2 : sales → inventory/analytics (gRPC), sales → einvoice (SOAP), purchase → inventory (gRPC) |

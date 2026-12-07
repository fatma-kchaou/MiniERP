# Scénario de démonstration (15 minutes)

Objectif : montrer en direct les trois styles (REST, gRPC, SOAP), les appels entre services, la résilience et la boutique.
Préparer avant la séance : `docker compose up -d --build`, un compte ADMIN (`.env`), Postman ouvert,
deux onglets navigateur (ERP `http://localhost:4200`, boutique `http://localhost:4200/boutique`), un terminal grpcurl.

| Temps | Étape | Ce qu'on montre | Qui |
|---|---|---|---|
| 0:00 | Architecture | Schéma (docs/architecture.md), 7 conteneurs `docker compose ps` tous *healthy* | M6 |
| 1:30 | Connexion ERP | Login ADMIN ; un CASHIER ne voit pas Achats/Utilisateurs ; 401/403 dans Postman | M1 |
| 3:00 | Vente caisse | Caisse : 2 produits → facture PDF, TVA 19 % + timbre ; statut « Déclarée » (SOAP) | M2 |
| 4:30 | Stock gRPC | grpcurl `GetProduct` avant/après : stock décrémenté par `ReserveStock` ; vente > stock → 409 | M4 |
| 6:00 | Temps réel | Tableau de bord : CA du jour qui monte et alerte de stock bas qui arrive (flux gRPC → SSE) | M6 |
| 7:00 | Achats | Bon de commande → « Réceptionner » → stock remonte (gRPC `AddStock`) | M3 |
| 8:00 | SOAP | WSDL, `CalculerTaxes`, puis SOAP Fault (matricule invalide, facture déjà déclarée) | M5 |
| 9:30 | Panne simulée | `docker compose stop einvoice-service` → vente acceptée « En attente », circuit OPEN dans `/actuator/health` ; restart → relance → « Déclarée » | M5 + M2 |
| 11:00 | Boutique | Visiteur : catalogue, recherche, fiche produit ; inscription ; panier ; commande → confirmation | M2 + M4 |
| 13:00 | Côté ERP | La commande en ligne apparaît dans les ventes (canal ONLINE), statistiques mises à jour | M2 |
| 13:30 | IA | Prévision 7 jours, anomalies, réapprovisionnement suggéré, « souvent achetés ensemble » | M6 |
| 14:30 | Qualité | `mvn test` vert / badge CI GitHub, collections Postman | Tous |

Plan B : si le réseau ou Docker pose problème, lancer `start-all.ps1` (XAMPP) ; garder des captures des étapes clés.
Répéter deux fois en chronométrant (US-59).

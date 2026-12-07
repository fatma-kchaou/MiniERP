# Partie IA d'analytics-service

## Ce que fait l'IA

| Fonction | Question métier | Méthode |
|---|---|---|
| **Prévision** | « Combien allons-nous vendre les 7 prochains jours ? » | Régression linéaire (tendance) × saisonnalité hebdomadaire, intervalle de confiance à 95 % |
| **Détection d'anomalies** | « Quels jours ou quelles ventes sont anormaux ? » | Score z modifié (médiane + écart absolu médian), corrigé du jour de la semaine |
| **Synthèse** | « Résume-moi la situation » | Chiffres clés + phrases en français générées à partir des deux modèles |

Tout est codé **en Java, dans le service**. Il n'y a ni modèle à télécharger, ni service externe, ni GPU. Le service reste léger dans Docker, et chaque calcul s'explique.

## Comment ça marche

### 1. Prévision : `SalesForecaster`

On décompose la série en **tendance × effet du jour de la semaine**.

1. **Nettoyage.** Les journées anormales (par exemple une grosse commande exceptionnelle) sont remplacées par la médiane des autres jours du même jour de la semaine. Sinon, elles fausseraient la tendance.
2. **Saisonnalité.** On trace une droite sur les ventes, puis on calcule pour chaque jour le rapport « vente réelle / droite ». Le **facteur** d'un jour de la semaine est la **médiane** de ses rapports. Par exemple, samedi = 1,45 veut dire 45 % de plus qu'un jour moyen.
3. **Tendance.** On divise chaque vente par son facteur (désaisonnalisation), puis on apprend une droite `y = a + b × jour` par les **moindres carrés**.
4. **Prévision.** On prolonge la droite, puis on multiplie par le facteur du jour.
5. **Intervalle de confiance à 95 %.** C'est la prévision ± 1,96 × l'écart-type des erreurs passées.
6. **Évaluation honnête (backtest).** On **cache les 7 derniers jours** au modèle, on les prévoit, puis on mesure l'erreur moyenne en % (MAPE). Cette erreur est renvoyée dans `backtestErrorPercent`.

### 2. Anomalies : `AnomalyDetector`

On calcule un score pour chaque valeur :

`score = 0,6745 × (valeur − médiane) / MAD`

- Si |score| > 3,5, c'est une **anomalie** : un **PIC** si le score est positif, une **CHUTE** s'il est négatif.
- On utilise la **médiane** et non la moyenne : une valeur énorme ne fausse pas le calcul. C'est une méthode **robuste**.
- Pour les journées, on compare chaque jour à ce qu'on attend **pour ce jour de la semaine**. Ainsi, un samedi chargé n'est pas signalé.

## Où se trouve le code

| Fichier (`analytics-service/src/main/java/tn/minierp/analytics/…`) | Rôle |
|---|---|
| `ai/LinearTrend.java` | Régression linéaire (moindres carrés, R², écart-type) |
| `ai/SalesForecaster.java` | Prévision : saisonnalité, tendance, intervalle, backtest |
| `ai/AnomalyDetector.java` | Score z modifié |
| `service/AiAnalyticsService.java` | Transforme les ventes en série par jour, nettoie, appelle les modèles, rédige la synthèse, crée les données de démo |
| `web/AiController.java` | API REST `/api/v1/analytics/ai/...` |
| `grpc/AnalyticsGrpcService.java` | RPC gRPC `ForecastSales` et `DetectAnomalies` |
| `src/main/proto/analytics.proto` | Contrat gRPC : 2 RPC et 7 messages ajoutés |

## Tester avec REST (Postman)

Les routes passent par la gateway et sont réservées aux rôles **ADMIN** et **MANAGER**. Les données de démonstration sont réservées à **ADMIN**.

| Méthode | Route | Rôle |
|---|---|---|
| POST | `/api/v1/analytics/ai/demo-data?days=90` | crée 90 jours de ventes de démonstration (sale_id négatif, factures `DEMO-…`) |
| GET | `/api/v1/analytics/ai/forecast?days=7&history=60` | prévision |
| GET | `/api/v1/analytics/ai/anomalies?from=AAAA-MM-JJ&to=AAAA-MM-JJ&threshold=3.5` | anomalies (par défaut : les 30 derniers jours) |
| GET | `/api/v1/analytics/ai/insights?history=30` | synthèse en français |
| DELETE | `/api/v1/analytics/ai/demo-data` | supprime la démonstration (les vraies ventes sont conservées) |

Codes HTTP :
- **400** : paramètre invalide ;
- **401** : pas de jeton ;
- **403** : rôle CASHIER ;
- **422** : pas assez d'historique (au moins 7 jours, dont 3 avec des ventes).

Pour tout tester d'un coup :
1. Importe la collection `postman/MiniERP-IA.postman_collection.json` (**Ctrl+O**).
2. Choisis l'environnement **MiniERP local**.
3. Lance **Run collection**.

Swagger affiche aussi la documentation : http://localhost:8090/swagger-ui.html, puis choisis **analytics-service (IA)** en haut à droite.

## Tester avec gRPC (Postman, onglet gRPC, `localhost:9095`)

1. Clique sur **Use server reflection**, puis choisis la méthode.
2. Lance d'abord `POST /demo-data` en REST pour avoir un historique.

| Méthode | Message | Résultat |
|---|---|---|
| `ForecastSales` | `{ "horizon_days": 7, "history_days": 60 }` | les points prévus, le total, le R² et l'erreur du backtest |
| `DetectAnomalies` | `{ "from_date": "", "to_date": "", "threshold": 3.5 }` | les journées anormales (vide = les 30 derniers jours) |
| `ForecastSales` (erreur) | `{ "horizon_days": 99 }` | **3 INVALID_ARGUMENT** |
| `ForecastSales` sans historique | `{ }` | **9 FAILED_PRECONDITION** |

**Évolution du contrat :** on a seulement **ajouté** des RPC et des messages. La copie de `analytics.proto` dans sales-service n'a pas changé, et sales-service continue d'appeler `RecordSale` sans être recompilé. C'est la règle d'évolution des contrats Protobuf.

## Consommer une API externe : Google Gemini (route `/advice`)

analytics-service **consomme l'API REST de Google Gemini** pour rédiger une analyse et des conseils.

```
Postman/front ──REST──► gateway ──► analytics-service
                                       │ 1. calcule les chiffres en Java (insights : prévision, anomalies)
                                       │ 2. POST https://generativelanguage.googleapis.com/v1beta/models/{GEMINI_MODEL}:generateContent
                                       │    en-tête x-goog-api-key = GEMINI_API_KEY   (circuit breaker Resilience4j « gemini »)
                                       ▼ 3. renvoie le texte de Gemini  —  ou, si Gemini échoue, des conseils par règles (repli)
```

| Méthode | Route | Rôle |
|---|---|---|
| GET | `/api/v1/analytics/ai/advice?history=30` | ADMIN, MANAGER |

Réponse : `source` (`GEMINI` ou `REGLES`), `model`, `advice` (texte), `fallbackReason` (pourquoi le repli), `facts` (chiffres envoyés).

**Configuration (`.env`) :**

| Variable | Rôle |
|---|---|
| `GEMINI_API_KEY` | clé gratuite créée sur https://aistudio.google.com/apikey (vide = repli) |
| `GEMINI_MODEL` | modèle, par défaut `gemini-3.5-flash-lite` (palier gratuit) |
| `GEMINI_TIMEOUT_MS` | délai max (8000 ms, sous les 10 s de la gateway) |

**Bonnes pratiques SOA appliquées :**
- **Secret hors du code** : la clé est dans `.env` (ignoré par git), envoyée en en-tête, jamais dans l'URL ni les logs.
- **Résilience** : délai maximal + circuit breaker (après 2 échecs sur 4, Gemini n'est plus appelé pendant 30 s).
- **Dégradation gracieuse** : si Gemini est absent, lent, en panne ou hors quota (HTTP 429), la route répond quand même (200, `source = REGLES`).
- **Données minimales** : seuls des chiffres agrégés sont envoyés à Google (aucun client, aucune facture).
- **Pas d'hallucination de chiffres** : les calculs restent en Java ; la consigne interdit à Gemini d'inventer des chiffres.

Code : `client/GeminiClient.java`, `service/AiAdvisorService.java`, `web/AiAdviceController.java`.

## Tests automatiques (22 tests IA)

- `GeminiClientTest` (5) : API Gemini **simulée** (MockRestServiceServer) : clé en en-tête, texte sans la « réflexion », 429, clé absente, circuit ouvert.
- `AiAdvisorServiceTest` (2) : Gemini reçoit les vrais chiffres ; repli sur les règles si Gemini est indisponible.

- `SalesForecasterTest` (5) : droite parfaite, croissance, samedi fort, jamais de prévision négative, historique trop court.
- `AnomalyDetectorTest` (4) : pic et chute détectés, aucune fausse alerte, médiane robuste, valeurs identiques.
- `AiAnalyticsServiceTest` (3) : un samedi chargé n'est pas une anomalie, la prévision ignore le pic, erreur 400.
- `AiControllerTest` (3, test d'intégration REST) : 200, 422 et 400 avec le format d'erreur commun.

Lancer les tests : `mvn -pl analytics-service test`.

## Limites et pistes d'amélioration (pour le rapport)

- Le modèle est volontairement **simple et explicable**. Avec beaucoup d'historique, on pourrait passer à Holt-Winters, ARIMA ou Prophet.
- Il ne connaît pas les **jours fériés, le Ramadan ni la rentrée**. On pourrait les ajouter comme facteurs supplémentaires.
- Une prévision **par produit**, croisée avec le stock d'inventory, donnerait un « risque de rupture dans N jours ».
- Un LLM pourrait reformuler la synthèse, avec un **repli** vers les phrases actuelles si le LLM est indisponible.

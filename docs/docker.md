# Lancer MiniERP Cloud avec Docker

## Prérequis

- Docker Desktop démarré, avec environ 6 Go de disque libre.
- Un fichier `.env` à la racine. C'est une copie de `.env.example` avec les valeurs remplies, y compris la section **Docker Compose**.

## Une seule commande

```powershell
docker compose up -d --build
```

Le premier lancement prend de 5 à 10 minutes, car Maven télécharge les dépendances. Les lancements suivants sont beaucoup plus rapides.

## Suivre le démarrage

```powershell
docker compose ps            # colonne STATUS : "healthy" = le service est prêt
docker compose logs -f sales-service
```

Les services démarrent dans cet ordre, grâce à `healthcheck` et `depends_on` :

1. **mysql**
2. **auth**, **inventory**, **analytics** et **einvoice**
3. **sales** et **purchase**
4. **api-gateway**

## Adresses

| Quoi | Adresse |
|---|---|
| API REST (gateway) et Swagger | http://localhost:8090/swagger-ui.html |
| SOAP (WSDL) | http://localhost:8096/ws/einvoice.wsdl |
| gRPC inventory (Postman) | localhost:9094 |
| gRPC analytics (Postman) | localhost:9095 |
| Base MySQL (consultation) | localhost:3307, compte `DOCKER_DB_USERNAME` |

Les autres ports (8091 à 8095) restent **à l'intérieur** du réseau `minierp-net`. Pour les appels REST, on passe par la gateway.

## Ce que montre chaque exigence

| Exigence | Où la trouver |
|---|---|
| Un Dockerfile multi-stage par service | `*/Dockerfile` : une étape Maven + JDK 17, puis une étape avec seulement le JRE 17 Alpine (image légère, sans root) |
| Réseau dédié | `networks: minierp-net` |
| Volume pour les données | `volumes: mysql-data` (les données restent après `docker compose down`) |
| healthcheck | Actuator `/actuator/health` pour chaque service, `mysqladmin ping` pour MySQL |
| Ordre de démarrage | `depends_on: condition: service_healthy` |
| Découverte des services par DNS | `inventory-service:9094` (gRPC), `einvoice-service:8096/ws` (SOAP), `http://sales-service:8092` (gateway) |
| Configuration externalisée | `.env` (jamais commité), `.env.example` (modèle sans secret) ; aucun secret dans les images (`.dockerignore` exclut `.env`) |
| Logs sur la sortie standard | `docker compose logs <service>` |

## Commandes utiles

```powershell
docker compose stop inventory-service    # simuler une panne
docker compose start inventory-service
docker compose down                       # arrêter (les données restent)
docker compose down -v                    # arrêter ET effacer la base
```

> Docker et le lancement local (`start-all.ps1`) utilisent les mêmes ports, 8090, 8096, 9094 et 9095. Il faut donc lancer `stop-all.ps1` avant `docker compose up`.

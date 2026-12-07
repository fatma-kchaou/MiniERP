# MiniERP Cloud sur Kubernetes (bonus)

Docker Compose reste la méthode principale (`docker compose up -d --build`). Ce dossier montre la **même application
orchestrée par Kubernetes** : redémarrage automatique des pods en panne, sondes de santé, mise à l'échelle,
configuration et secrets gérés par le cluster.

## Correspondance Docker Compose → Kubernetes

| Docker Compose | Kubernetes (ce dossier) |
|---|---|
| un service `auth-service:` | un **Deployment** (les pods) + un **Service** (nom DNS stable `auth-service`) |
| `postgres`, `rabbitmq` + volumes | **StatefulSet** + **PersistentVolumeClaim** (données conservées) |
| réseau `minierp-net` | **Namespace** `minierp` (DNS interne : `postgres`, `inventory-service:9094`…) |
| `env_file: .env` | **Secret** `minierp-env` créé depuis `.env` par `deploy.ps1` (jamais commité) |
| `docker/postgres-init.sh` monté | **ConfigMap** `postgres-init` monté dans `/docker-entrypoint-initdb.d` |
| `healthcheck` | **startupProbe**, **readinessProbe** (trafic seulement si prêt), **livenessProbe** (redémarrage si bloqué) |
| `depends_on: service_healthy` | **initContainers** qui attendent PostgreSQL, RabbitMQ ou inventory avant de démarrer |
| `mem_limit: 640m` | `resources.requests` / `resources.limits` |
| `ports: "8090:8090"` | Service **LoadBalancer** (Docker Desktop le publie sur `localhost`) |
| `restart: on-failure` | redémarrage automatique par Kubernetes (toujours actif) |

| Fichier | Contenu |
|---|---|
| `00-namespace.yaml` | espace de noms `minierp` |
| `10-postgres.yaml`, `11-rabbitmq.yaml` | StatefulSets, volumes, Services (`rabbitmq-ui` publié sur 15672) |
| `20…25-*-service.yaml` | les 6 microservices (Deployment + Service ClusterIP) |
| `30-api-gateway.yaml`, `31-frontend.yaml` | gateway (localhost:8090) et front (localhost:4200), en LoadBalancer |
| `optionnel/hpa-sales-service.yaml` | mise à l'échelle automatique de sales-service (1 à 3 pods), nécessite metrics-server |
| `deploy.ps1`, `stop.ps1` | déployer, mettre en pause |

## Lancer

1. **Docker Desktop → Settings → Kubernetes → cocher « Enable Kubernetes » → Apply & restart** (2 à 5 min la première
   fois). En bas à gauche de Docker Desktop, « Kubernetes running » doit s'afficher en vert.
2. **Arrêter Docker Compose** (mêmes ports) : `docker compose stop`
3. Depuis la racine du projet :

   ```powershell
   powershell -ExecutionPolicy Bypass -File k8s\deploy.ps1          # ajouter -Build si les images n'existent pas
   ```

4. Ouvrir http://localhost:4200 (ERP), http://localhost:8090/swagger-ui.html, http://localhost:15672 (RabbitMQ).

Les images `minierp/*:1.0.0` sont celles construites par `docker compose build` : le Kubernetes de Docker Desktop
utilise directement les images locales (aucun registre nécessaire).

## Commandes utiles (démonstration)

```powershell
kubectl -n minierp get pods,svc                       # état de tous les pods et Services
kubectl -n minierp logs -f deploy/sales-service       # logs d'un service
kubectl -n minierp describe pod -l app=sales-service  # détails (sondes, redémarrages, événements)

# Auto-réparation : on « tue » un pod, Kubernetes en recrée un tout seul
kubectl -n minierp delete pod -l app=analytics-service
kubectl -n minierp get pods -w

# Mise à l'échelle : 2 instances de sales-service, le Service répartit les requêtes
kubectl -n minierp scale deploy/sales-service --replicas=2

# Tester gRPC et SOAP depuis Postman (ports non publiés par défaut)
kubectl -n minierp port-forward svc/inventory-service 9094:9094
kubectl -n minierp port-forward svc/einvoice-service 8096:8096
```

## Arrêter

```powershell
powershell -ExecutionPolicy Bypass -File k8s\stop.ps1   # pause : 0 pod, données gardées
kubectl delete namespace minierp                        # TOUT supprimer, y compris la base Kubernetes
```

Pour revenir à Docker Compose : mettre Kubernetes en pause (`stop.ps1`), puis `docker compose up -d`.
Les bases de Compose et de Kubernetes sont **séparées** (volumes différents).

## Ressources

L'application complète demande environ 3 Go de mémoire dans Docker Desktop (identique à Compose) ; Kubernetes ajoute
environ 1 Go pour lui-même. Désactiver Kubernetes dans Docker Desktop quand il ne sert pas libère cette mémoire.

# Déploiement cloud : front sur Vercel, backend sur un VPS

```
navigateur ──► Vercel (front Angular) ──/api/*──► https://api.monsite.tn (Caddy, HTTPS)
                                                        └─► api-gateway ─► 6 microservices ─► PostgreSQL, RabbitMQ
```

## 1. Le serveur (VPS)

- Louer un VPS Ubuntu 24.04 avec **8 Go de RAM** et 4 vCPU minimum (Hetzner, DigitalOcean...). Avec 4 Go, Spring démarre
  très lentement et les conteneurs se font tuer (observé en local).
- Créer un enregistrement DNS **A** : `api.monsite.tn` → adresse IP du serveur.
- Ouvrir uniquement les ports 22, 80 et 443 (pare-feu du fournisseur ou `ufw`).
- Installer Docker : `curl -fsSL https://get.docker.com | sh`

## 2. Lancer le backend

```bash
git clone <votre-depot> minierp && cd minierp
bash deploy/init-env.sh api.monsite.tn https://monsite.vercel.app admin@monsite.tn   # génère .env + secrets
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.yml -f docker-compose.prod.yml ps                  # tout doit être "healthy"
```

Le premier build dure 10 à 15 minutes. Test : `https://api.monsite.tn/swagger-ui.html`.

## 3. Le front sur Vercel

1. Dans `frontend/vercel.json`, remplacer `api.CHANGE-ME.example` par `api.monsite.tn`.
2. Importer le dépôt dans Vercel, **Root Directory = `frontend`** (le reste est dans `vercel.json`).
3. Déployer. Le domaine Vercel obtenu doit être celui passé à `init-env.sh` (variable `CORS_ALLOWED_ORIGINS` du `.env`).
   S'il change : modifier `.env` puis `docker compose ... up -d api-gateway`.

## Points d'attention

- **Flux SSE** (alertes de stock, CA en direct) : la réécriture Vercel peut couper les connexions longues.
  Si ces écrans se déconnectent, mettre `apiUrl: 'https://api.monsite.tn/api/v1'` dans
  `frontend/src/environments/environment.prod.ts` (appel direct, le CORS est déjà autorisé).
- **Sauvegarde** : `docker compose exec postgres pg_dumpall -U minierp > sauvegarde.sql` (à planifier).
- **Mises à jour** : `git pull` puis la même commande `up -d --build`.
- Ne jamais commiter `.env`. Changer le mot de passe admin après la première connexion.

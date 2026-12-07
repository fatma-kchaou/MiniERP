#!/usr/bin/env bash
# Crée le fichier .env de production avec des secrets aléatoires.
# Usage (sur le serveur, à la racine du projet) :
#   bash deploy/init-env.sh api.monsite.tn https://monsite.vercel.app admin@monsite.tn
set -euo pipefail

API_DOMAIN="${1:?Usage: init-env.sh <domaine-api> <url-vercel> <email-admin>}"
VERCEL_URL="${2:?URL du front Vercel manquante (ex. https://monsite.vercel.app)}"
ADMIN_EMAIL="${3:?Email admin manquant}"

[ -f .env ] && { echo ".env existe déjà : renommez-le avant de relancer." >&2; exit 1; }

rand_b64() { openssl rand -base64 64 | tr -d '\n'; }
rand_pw()  { openssl rand -hex 16; }
ADMIN_PASSWORD="$(openssl rand -base64 18 | tr -d '/+=\n')"

sed -e "s|__API_DOMAIN__|${API_DOMAIN}|g" \
    -e "s|__VERCEL_URL__|${VERCEL_URL%/}|g" \
    -e "s|__JWT_SECRET__|$(rand_b64)|" \
    -e "s|__ADMIN_EMAIL__|${ADMIN_EMAIL}|" \
    -e "s|__ADMIN_PASSWORD__|${ADMIN_PASSWORD}|" \
    -e "s|__DB_ROOT_PASSWORD__|$(rand_pw)|" \
    -e "s|__DB_PASSWORD__|$(rand_pw)|" \
    -e "s|__RABBIT_PASSWORD__|$(rand_pw)|" \
    deploy/.env.prod.example > .env
chmod 600 .env

echo "Fichier .env créé."
echo "Compte administrateur : ${ADMIN_EMAIL}  /  mot de passe : ${ADMIN_PASSWORD}"
echo "(notez-le maintenant, il n'est affiché qu'une fois ; changez-le après la première connexion)"

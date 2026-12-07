#!/bin/bash
# Lancé UNE SEULE FOIS par l'image PostgreSQL, au premier démarrage (volume vide).
# 1) crée le compte applicatif (les services ne se connectent pas avec le super-utilisateur) ;
# 2) crée les 6 bases, une par microservice, dont ce compte est propriétaire.
set -e
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-EOSQL
  CREATE ROLE "${APP_DB_USER}" LOGIN PASSWORD '${APP_DB_PASSWORD}';
  CREATE DATABASE erp_auth      OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_sales     OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_purchase  OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_inventory OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_analytics OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_einvoice  OWNER "${APP_DB_USER}" ENCODING 'UTF8';
  CREATE DATABASE erp_lite      OWNER "${APP_DB_USER}" ENCODING 'UTF8';
EOSQL
echo "MiniERP : compte ${APP_DB_USER} et 6 bases PostgreSQL créés"

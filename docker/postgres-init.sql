-- Lancement local (PostgreSQL installé sur le PC) : à exécuter une fois avec psql en super-utilisateur.
-- En Docker, docker/postgres-init.sh fait la même chose automatiquement.
CREATE DATABASE erp_auth;
CREATE DATABASE erp_sales;
CREATE DATABASE erp_purchase;
CREATE DATABASE erp_inventory;
CREATE DATABASE erp_analytics;
CREATE DATABASE erp_einvoice;

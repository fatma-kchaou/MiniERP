#!/bin/bash
# Lancé UNE SEULE FOIS par l'image MariaDB, au premier démarrage (volume vide).
# 1) crée les 6 bases (une par microservice) ; 2) donne au compte applicatif les droits
#    sur ces bases seulement (pas de root pour les services).
set -e
mariadb -uroot -p"${MARIADB_ROOT_PASSWORD}" < /docker-entrypoint-initdb.d/sql/mysql-init.sql
mariadb -uroot -p"${MARIADB_ROOT_PASSWORD}" -e "GRANT ALL PRIVILEGES ON \`erp\_%\`.* TO '${MARIADB_USER}'@'%'; FLUSH PRIVILEGES;"
echo "MiniERP : 6 bases créées, droits donnés à ${MARIADB_USER}"

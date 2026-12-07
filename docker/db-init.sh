#!/bin/bash
# Lancé UNE SEULE FOIS par l'image MySQL, au premier démarrage (volume vide).
# 1) crée les 6 bases (une par microservice) ; 2) donne au compte applicatif les droits
#    sur ces bases seulement (les services ne se connectent pas en root).
set -e
mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" < /docker-entrypoint-initdb.d/sql/mysql-init.sql
mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "GRANT ALL PRIVILEGES ON \`erp\_%\`.* TO '${MYSQL_USER}'@'%'; FLUSH PRIVILEGES;"
echo "MiniERP : 6 bases créées, droits donnés à ${MYSQL_USER}"

#!/bin/bash
set -eu

: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD is required}"
: "${MYSQL_REPLICATION_PASSWORD:?MYSQL_REPLICATION_PASSWORD is required}"
: "${MYSQL_READER_PASSWORD:?MYSQL_READER_PASSWORD is required}"

until mysqladmin ping -h mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" --silent; do sleep 2; done
mysqldump -h mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" \
  --single-transaction --set-gtid-purged=ON --databases bike_assembly_mes \
  | mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}"
mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CHANGE REPLICATION SOURCE TO
  SOURCE_HOST='mysql',
  SOURCE_PORT=3306,
  SOURCE_USER='mes_repl',
  SOURCE_PASSWORD='${MYSQL_REPLICATION_PASSWORD}',
  SOURCE_AUTO_POSITION=1;
START REPLICA;
CREATE USER IF NOT EXISTS 'mes_reader'@'%' IDENTIFIED BY '${MYSQL_READER_PASSWORD}';
GRANT SELECT ON bike_assembly_mes.* TO 'mes_reader'@'%';
GRANT REPLICATION CLIENT ON *.* TO 'mes_reader'@'%';
FLUSH PRIVILEGES;
SQL

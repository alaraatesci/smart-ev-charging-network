#!/bin/bash
# Runs once, on the FIRST start of an empty PostgreSQL volume (docker-entrypoint-initdb.d).
# Creates one database and one login role per backend service, so no service can read another
# service's data. A service whose password variable is empty is skipped.
# To re-run: docker compose down -v && docker compose up -d
set -euo pipefail

create_service_db() {
  local db="$1" user="$2" password="$3"
  if [[ -z "$password" ]]; then
    echo "init: skipping $db (no password configured)"
    return
  fi
  echo "init: creating role $user and database $db"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
       -v db="$db" -v usr="$user" -v pwd="$password" <<'SQL'
CREATE ROLE :"usr" LOGIN PASSWORD :'pwd';
CREATE DATABASE :"db" OWNER :"usr";
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
SQL
}

create_service_db station_db     "${STATION_DB_USER:-station_user}"         "${STATION_DB_PASSWORD:-}"
create_service_db reservation_db "${RESERVATION_DB_USER:-reservation_user}" "${RESERVATION_DB_PASSWORD:-}"
create_service_db charging_db    "${CHARGING_DB_USER:-charging_user}"       "${CHARGING_DB_PASSWORD:-}"
create_service_db billing_db     "${BILLING_DB_USER:-billing_user}"         "${BILLING_DB_PASSWORD:-}"

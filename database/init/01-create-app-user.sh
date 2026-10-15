#!/bin/bash
# Runs once, when the PostgreSQL container starts with an empty volume.
# Creates the application account. Its rights on each table are granted
# by the Flyway migrations (V7__grant_app_permissions.sql).
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE ROLE "$DB_APP_USER" LOGIN PASSWORD '$DB_APP_PASSWORD';
    GRANT CONNECT ON DATABASE "$POSTGRES_DB" TO "$DB_APP_USER";
    GRANT USAGE ON SCHEMA public TO "$DB_APP_USER";
EOSQL

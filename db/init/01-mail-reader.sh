#!/bin/sh
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v reader_password="$DB_READER_PASSWORD" <<'SQL'
CREATE ROLE mail_reader LOGIN PASSWORD :'reader_password';
CREATE SCHEMA IF NOT EXISTS mailforge AUTHORIZATION mailforge;
GRANT USAGE ON SCHEMA mailforge TO mail_reader;
SQL

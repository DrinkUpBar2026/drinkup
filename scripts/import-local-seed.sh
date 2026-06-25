#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: ./scripts/import-local-seed.sh /path/to/dms-export.sql"
  exit 1
fi

SQL_FILE="$1"

if [ ! -f "$SQL_FILE" ]; then
  echo "SQL file not found: $SQL_FILE"
  exit 1
fi

cd "$(dirname "$0")/.."

./scripts/prepare-local-schema.sh

echo "Importing DMS seed SQL into local MariaDB..."
echo "File: $SQL_FILE"

docker compose exec -T mariadb mariadb -utest -ptest drinkup < "$SQL_FILE"

echo
echo "Import finished. Running seed check..."
./scripts/check-local-seed.sh

#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

echo "Preparing local schema for DMS seed import..."

docker compose exec -T mariadb mariadb -utest -ptest drinkup <<'SQL'
alter table prompt_content
  modify column system_prompt longtext null;

alter table prompt_content
  add column if not exists created_at datetime null;

alter table prompt_content
  add column if not exists updated_at datetime null;

alter table theme_settings
  modify column theme_content longtext null;

alter table theme_settings
  modify column image_config longtext null;

alter table theme_settings
  modify column image_prompt longtext null;
SQL

echo "Local schema is ready."

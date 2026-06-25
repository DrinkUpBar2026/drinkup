#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

echo "Checking local seed data in Docker MariaDB..."

docker compose exec -T mariadb mariadb -utest -ptest drinkup <<'SQL'
select count(*) as prompt_content_count from prompt_content;
select type, name from prompt_content order by type;
select count(*) as theme_settings_count from theme_settings;
select type from theme_settings order by type;
SQL

echo
echo "Expected minimum:"
echo "- prompt_content should contain CHAT, CHAT_STREAM, BARTENDER, IMAGE_RECOGNITION, TRANSLATE, MATERIAL_ANALYSIS"
echo "- theme_settings should contain PHILOSOPHY, CYBER_WORK, MOVIE, RANDOM"

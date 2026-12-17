#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
if [[ ! -f .env ]]; then
  echo "Файл .env не найден" >&2
  exit 1
fi

MANAGER_EMAIL="$(sed -n 's/^MANAGER_EMAIL=//p' .env | tail -n 1 | tr '[:upper:]' '[:lower:]')"
DB_USER="$(sed -n 's/^DB_USER=//p' .env | tail -n 1)"
DB_NAME="$(sed -n 's/^DB_NAME=//p' .env | tail -n 1)"
DB_USER="${DB_USER:-kiberzapis}"
DB_NAME="${DB_NAME:-kiberzapis}"
EXPECTED='УДАЛИТЬ ВСЕ ДАННЫЕ KIBERZAPIS'
CONFIRMATION="${KIBERZAPIS_RESET_CONFIRMATION:-}"

if [[ -z "$MANAGER_EMAIL" ]]; then
  echo "MANAGER_EMAIL не задан в .env" >&2
  exit 1
fi
if [[ "$CONFIRMATION" != "$EXPECTED" ]]; then
  printf 'Операция удалит всех пользователей, кроме %s, и все учебные данные.\n' "$MANAGER_EMAIL"
  read -r -p "Введите подтверждение [$EXPECTED]: " CONFIRMATION
fi
if [[ "$CONFIRMATION" != "$EXPECTED" ]]; then
  echo "Подтверждение не совпало. Ничего не удалено." >&2
  exit 2
fi

echo "Создаю резервную копию перед очисткой…"
bash scripts/backup.sh

echo "Очищаю данные в одной транзакции…"
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U "$DB_USER" -d "$DB_NAME" \
  -v manager_email="$MANAGER_EMAIL" <<'SQL'
BEGIN;
CREATE TEMP TABLE reset_manager ON COMMIT DROP AS
SELECT id FROM users
WHERE lower(email) = :'manager_email'
  AND role = 'MANAGER'
  AND status = 'ACTIVE'
  AND deleted_at IS NULL;

DO $$
BEGIN
  IF (SELECT count(*) FROM reset_manager) <> 1 THEN
    RAISE EXCEPTION 'Главный менеджер не найден или не активен. Очистка отменена.';
  END IF;
END $$;

DELETE FROM password_recoveries;
DELETE FROM notification_jobs;
DELETE FROM auth_sessions;
DELETE FROM grades;
DELETE FROM cyberon_transactions;
DELETE FROM bookings;
DELETE FROM reviews;
DELETE FROM materials;
DELETE FROM lessons;
DELETE FROM children;
DELETE FROM groups;
DELETE FROM topics;
DELETE FROM notification_settings
WHERE user_id <> (SELECT id FROM reset_manager);
DELETE FROM users WHERE id <> (SELECT id FROM reset_manager);
UPDATE users
SET device_token = NULL,
    device_token_updated_at = NULL,
    updated_at = now()
WHERE id = (SELECT id FROM reset_manager);
COMMIT;

SELECT id, email, full_name, role, status FROM users;
SELECT
  (SELECT count(*) FROM users) AS users,
  (SELECT count(*) FROM children) AS children,
  (SELECT count(*) FROM lessons) AS lessons,
  (SELECT count(*) FROM groups) AS groups,
  (SELECT count(*) FROM topics) AS topics,
  (SELECT count(*) FROM bookings) AS bookings,
  (SELECT count(*) FROM reviews) AS reviews;
SQL

echo "Готово. Все сессии отозваны; войдите под главным менеджером заново."

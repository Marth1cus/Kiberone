#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
if [[ ! -f .env ]]; then
  echo "Файл .env не найден" >&2
  exit 1
fi
DB_USER="$(sed -n 's/^DB_USER=//p' .env | tail -n 1)"
DB_NAME="$(sed -n 's/^DB_NAME=//p' .env | tail -n 1)"
DB_USER="${DB_USER:-kiberzapis}"
DB_NAME="${DB_NAME:-kiberzapis}"

BACKUP_DIR="${1:-/var/backups/kiberzapis}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
TARGET_DIR="$BACKUP_DIR/$STAMP"
mkdir -p "$TARGET_DIR"
chmod 700 "$BACKUP_DIR" "$TARGET_DIR"

docker compose exec -T db pg_dump -U "$DB_USER" -d "$DB_NAME" --format=plain --no-owner > "$TARGET_DIR/kiberzapis.sql"
gzip -9 "$TARGET_DIR/kiberzapis.sql"
sha256sum "$TARGET_DIR/kiberzapis.sql.gz" > "$TARGET_DIR/SHA256SUMS"
find "$BACKUP_DIR" -mindepth 1 -maxdepth 1 -type d -mtime +14 -exec rm -rf -- {} +
echo "Резервная копия создана: $TARGET_DIR"

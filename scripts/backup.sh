#!/usr/bin/env sh
# Backs up the database of the Docker stack (E29-04). Usage: sh scripts/backup.sh [folder]
set -eu
cd "$(dirname "$0")/.."
dir=${1:-backups}
keep=${BACKUP_KEEP_DAYS:-14}
file="$dir/dayora-$(date +%Y%m%d-%H%M%S).dump"
mkdir -p "$dir"

# written under another name first: a file called .dump is always complete
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom' > "$file.part"
docker compose exec -T postgres pg_restore --list < "$file.part" > /dev/null
mv "$file.part" "$file"

find "$dir" -name 'dayora-*.dump' -mtime "+$keep" -exec rm -f {} +
echo "$file"

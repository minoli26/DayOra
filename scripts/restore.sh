#!/usr/bin/env sh
# Restores a backup made by backup.sh (E29-04).
#   sh scripts/restore.sh <file> --check    restore into a temporary database, compare it with the live one, drop it
#   sh scripts/restore.sh <file> --replace  replace the live database; the old one is kept under another name
set -eu
file=${1:?"Usage: sh scripts/restore.sh <file> --check|--replace"}
mode=${2:?"Usage: sh scripts/restore.sh <file> --check|--replace"}
file=$(cd "$(dirname "$file")" && pwd)/$(basename "$file")
cd "$(dirname "$0")/.."

db() { docker compose exec -T dayora sh -c "$1" sh "$2" "${3:-}"; }
sql() { db 'psql -U "$POSTGRES_USER" -d "$1" -qAtX -v ON_ERROR_STOP=1 -c "$2"' "$1" "$2"; }
live=$(db 'echo "$POSTGRES_DB"' '' | tr -d '\r')
new="${live}_restore"

counts() {
  sql "$1" "select table_name || ' ' || (xpath('/row/n/text()', query_to_xml(format('select count(*) as n from %I.%I', table_schema, table_name), false, true, '')))[1]
            from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE' order by 1" | tr -d '\r'
}

sql postgres "drop database if exists \"$new\""
sql postgres "create database \"$new\""
db 'pg_restore -U "$POSTGRES_USER" -d "$1" --no-owner --exit-on-error' "$new" < "$file"

case $mode in
  --check)
    a=$(mktemp); b=$(mktemp)
    counts "$new" > "$a"; counts "$live" > "$b"
    sql postgres "drop database \"$new\""
    [ -s "$a" ] || { echo "The backup has no tables" >&2; exit 1; }
    echo "Restored $(wc -l < "$a") tables, $(awk '{n += $2} END {print n}' "$a") rows."
    if diff "$a" "$b" > /dev/null; then echo "Every table has as many rows as the live database."
    else echo "Differences (< backup, > live now). Expected when data changed after the backup:"; diff "$a" "$b" || true; fi
    rm -f "$a" "$b" ;;
  --replace)
    old="${live}_before_$(date +%Y%m%d%H%M%S)"
    docker compose exec -T dayora supervisorctl stop backend
    sql postgres "select pg_terminate_backend(pid) from pg_stat_activity where datname = '$live'" > /dev/null
    sql postgres "alter database \"$live\" rename to \"$old\""
    sql postgres "alter database \"$new\" rename to \"$live\""
    docker compose exec -T dayora supervisorctl start backend
    echo "Restored. The previous data is in the database $old; drop it when everything works." ;;
  *) echo "Unknown option $mode" >&2; exit 2 ;;
esac

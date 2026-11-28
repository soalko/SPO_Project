#!/bin/sh
# Вызывать из каталога проекта с окружением Compose стенда.
set -eu
: "${PR3_ENV:?Путь к env-файлу стенда}"
compose() {
    docker compose -p railway-pr3 --env-file "$PR3_ENV" -f docker-compose.yml -f deploy/pr3/compose.yml "$@"
}
failed=0
for service in db api gateway; do
    id=$(compose ps -aq "$service")
    state=missing
    if [ -n "$id" ]; then
        state=$(docker inspect -f '{{if .State.Running}}{{if .State.Health}}{{.State.Health.Status}}{{else}}running{{end}}{{else}}{{.State.Status}}{{end}}' "$id")
    fi
    echo "$service $state"
    case "$state" in running|healthy) ;; *) failed=1 ;; esac
done
disk=$(df -P . | awk 'END {gsub(/%/, "", $5); print $5}')
echo "Диск каталога проекта заполнен на $disk%"
if [ "$disk" -ge 95 ]; then failed=1; fi
compose stats --no-stream
exit "$failed"

#!/bin/sh
# Вывод сохраняется в истории Docker healthcheck.
set -eu
disk=$(df -P / | awk 'END {gsub(/%/, "", $5); print $5}')
available=$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)
echo "disk_used_pct=$disk memory_available_kib=$available"
[ "$disk" -lt 95 ] && [ "$available" -ge 65536 ] || exit 1
wget -T 4 -qO- http://127.0.0.1:8081/actuator/health | grep -q '"UP"'

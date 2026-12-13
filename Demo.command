#!/bin/bash
# Двойной щелчок в Finder или ./Demo.command из терминала.
set -euo pipefail
umask 077
cd "$(dirname "$0")"
root=$PWD
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
if [[ -x /Library/Java/JavaVirtualMachines/openjdk-25.jdk/Contents/Home/bin/java ]]; then
  export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-25.jdk/Contents/Home
  export PATH="$JAVA_HOME/bin:$PATH"
fi
for tool in java initdb pg_ctl psql openssl curl; do
  command -v "$tool" >/dev/null || { echo "Не найдена программа $tool. См. docs/DEMO.md"; exit 1; }
done
jar="$root/target/railway-booking.jar"
if [[ ! -f "$jar" || pom.xml -nt "$jar" || -n "$(find src/main -type f -newer "$jar" -print -quit)" ]]; then
  mvn -B -ntp -DskipTests package
fi
mkdir -p .demo
cd .demo
if [[ ! -d db ]]; then
  openssl rand -hex 24 > dbpass
  initdb -D db -U postgres --locale=en_US.UTF-8 -E UTF8 --auth=scram-sha-256 --pwfile=dbpass
fi
if [[ ! -f cashier ]]; then echo "K4$(openssl rand -hex 5)" > cashier; fi
if [[ ! -f admin ]]; then echo "A4$(openssl rand -hex 5)" > admin; fi
if [[ ! -f jwt ]]; then openssl rand -hex 48 > jwt; fi
pg_ctl -D db -l postgres.log -o "-h 127.0.0.1 -p 55438 -k /tmp" start
stop_demo() {
  if [[ -n "${app:-}" ]] && kill -0 "$app" 2>/dev/null; then
    kill "$app"
    wait "$app" || true
  fi
  pg_ctl -D db -m fast stop
}
trap stop_demo EXIT
trap 'exit 0' INT TERM HUP
export DB_USER=postgres DB_PASSWORD="$(cat dbpass)" JWT_SECRET="$(cat jwt)"
export DB_URL=jdbc:postgresql://127.0.0.1:55438/postgres
export APP_BOOTSTRAP_USERS_0_EMAIL=admin@demo.local APP_BOOTSTRAP_USERS_0_PASSWORD="$(cat admin)" APP_BOOTSTRAP_USERS_0_ROLE=ADMIN
export APP_BOOTSTRAP_USERS_1_EMAIL=cashier@demo.local APP_BOOTSTRAP_USERS_1_PASSWORD="$(cat cashier)" APP_BOOTSTRAP_USERS_1_ROLE=CASHIER
export TZ=Europe/Moscow
url=http://127.0.0.1:18560
java -jar "$jar" --server.address=127.0.0.1 --server.port=18560 >app.log 2>&1 &
app=$!
for i in {1..60}; do
  if ! kill -0 "$app" 2>/dev/null; then tail -30 app.log; exit 1; fi
  if grep -q 'Started RailwayApiApplication' app.log && curl -fsS "$url/actuator/health" | grep -q '"UP"'; then
    echo "Откройте $url"
    echo "Кассир         cashier@demo.local  $(cat cashier)"
    echo "Администратор  admin@demo.local    $(cat admin)"
    echo "Пароли указаны для первого входа. Для остановки нажмите Ctrl+C."
    wait "$app"
    exit 0
  fi
  sleep 1
done
tail -30 app.log
exit 1

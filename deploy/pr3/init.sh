#!/bin/sh
# Однократная подготовка локального учебного стенда; существующие секреты сохраняются.
set -eu
umask 077
dir="$(pwd)/.pr3"
mkdir "$dir"
mkdir "$dir/tls"
openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj /CN=localhost \
    -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' \
    -keyout "$dir/tls/server.key" -out "$dir/tls/server.crt"
{
    echo "TLS_DIR=$dir/tls"
    echo "DB_PASSWORD=$(openssl rand -hex 24)"
    echo "DB_ROOT_PASSWORD=$(openssl rand -hex 24)"
    echo "JWT_SECRET=$(openssl rand -hex 48)"
    echo "ADMIN_PASSWORD=A9$(openssl rand -hex 16)"
    echo 'HTTPS_PORT=18443'
} > "$dir/env"

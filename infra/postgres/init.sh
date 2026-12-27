#!/bin/sh
set -eu
for entry in 'keycloak:KC_DB_PASSWORD' 'customer:CUSTOMER_DB_PASSWORD' 'account:ACCOUNT_DB_PASSWORD' 'chat:CHAT_DB_PASSWORD' 'credit:CREDIT_DB_PASSWORD' 'credit_notification:CREDIT_NOTIFICATION_DB_PASSWORD'; do
  db=${entry%%:*}
  key=${entry#*:}
  case "$key" in
    KC_DB_PASSWORD) password=$KC_DB_PASSWORD ;;
    CUSTOMER_DB_PASSWORD) password=$CUSTOMER_DB_PASSWORD ;;
    ACCOUNT_DB_PASSWORD) password=$ACCOUNT_DB_PASSWORD ;;
    CHAT_DB_PASSWORD) password=$CHAT_DB_PASSWORD ;;
    CREDIT_DB_PASSWORD) password=$CREDIT_DB_PASSWORD ;;
    CREDIT_NOTIFICATION_DB_PASSWORD) password=$CREDIT_NOTIFICATION_DB_PASSWORD ;;
  esac
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -v role="$db" -v password="$password" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'role', :'password') \gexec
SQL
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -v database="$db" -v role="$db" <<'SQL'
SELECT format('CREATE DATABASE %I OWNER %I', :'database', :'role') \gexec
SQL
done

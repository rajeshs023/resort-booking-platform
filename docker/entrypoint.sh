#!/usr/bin/env bash
# Turns hosting variables (Render's DATABASE_URL and PORT) into the ones Spring Boot reads.
set -euo pipefail

decode() { printf '%b' "${1//%/\\x}"; }

case "${MODULE:-}" in
  auth-service) schema=auth ;;
  inventory-service) schema=inventory ;;
  booking-service) schema=booking ;;
  payment-service) schema=payment ;;
  *) schema="" ;;
esac

# An explicit DB_URL (as in docker-compose) always wins.
if [[ -n "$schema" && -n "${DATABASE_URL:-}" && -z "${DB_URL:-}" ]]; then
  rest="${DATABASE_URL#*://}"
  creds="${rest%@*}"
  location="${rest##*@}"
  hostport="${location%%/*}"
  path="${location#*/}"
  database="${path%%\?*}"
  params="currentSchema=${schema}"
  if [[ "$path" =~ sslmode=([a-z-]+) ]]; then params="${params}&sslmode=${BASH_REMATCH[1]}"; fi

  export DB_URL="jdbc:postgresql://${hostport}/${database}?${params}"
  DB_USER="$(decode "${creds%%:*}")"
  DB_PASSWORD="$(decode "${creds#*:}")"
  export DB_USER DB_PASSWORD

  # Set the schema explicitly too: some hosts (such as Neon) can drop the URL's currentSchema.
  export SPRING_DATASOURCE_HIKARI_CONNECTIONINITSQL="SET search_path TO ${schema}, public"
  export SPRING_FLYWAY_DEFAULTSCHEMA="$schema"
  export SPRING_JPA_PROPERTIES_HIBERNATE_DEFAULT_SCHEMA="$schema"
fi

if [[ -n "${PORT:-}" ]]; then export SERVER_PORT="$PORT"; fi

exec java -jar /app/app.jar
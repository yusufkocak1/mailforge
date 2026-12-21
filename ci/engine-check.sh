#!/bin/sh
# Validates the generated Postfix and Dovecot configuration of the modules
# selected in .env (COMPOSE_FILE) without touching running containers.
set -eu
COMPOSE="${COMPOSE:-docker compose}"

$COMPOSE build mailforge-postfix
$COMPOSE run --rm --no-deps -T mailforge-postfix postconf -n >/dev/null
echo "postfix: configuration OK"

if $COMPOSE config --services | grep -qx mailforge-dovecot; then
  $COMPOSE build mailforge-dovecot
  $COMPOSE run --rm --no-deps -T mailforge-dovecot doveconf -n >/dev/null
  echo "dovecot: configuration OK"
fi

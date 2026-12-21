#!/bin/sh
# Post-deploy checks: backend health, SMTP banners and IMAP greeting.
set -u
COMPOSE="${COMPOSE:-docker compose}"
TRIES="${SMOKE_TRIES:-30}"

wait_for() {
  label=$1; shift
  i=1
  while [ "$i" -le "$TRIES" ]; do
    if "$@" >/dev/null 2>&1; then echo "ok: $label"; return 0; fi
    sleep 5; i=$((i + 1))
  done
  echo "FAILED: $label"; return 1
}

backend_health() {
  docker exec mailforge-frontend wget -q -O- http://mailforge-backend:8080/actuator/health | grep -q '"UP"'
}
panel() {
  # 127.0.0.1, not localhost: Alpine resolves localhost to ::1 first and nginx
  # listens on IPv4 only, so busybox wget got "connection refused".
  docker exec mailforge-frontend wget -q -O- http://127.0.0.1/ | grep -q '<div id="app">'
}
smtp_banner() {
  docker exec mailforge-postfix sh -c "printf 'QUIT\r\n' | nc -w 5 localhost $1" | grep -q '^220 '
}
tls_greeting() {
  docker exec "$1" sh -c "printf '$3\\r\\n' | timeout 10 openssl s_client -quiet -connect localhost:$2 2>/dev/null | head -1" | grep -q "$4"
}

STATUS=0
wait_for "backend health" backend_health || STATUS=1
wait_for "panel" panel || STATUS=1
wait_for "submission 587" smtp_banner 587 || STATUS=1
services=$($COMPOSE config --services)
if echo "$services" | grep -qx mailforge-dovecot; then
  wait_for "smtp 25" smtp_banner 25 || STATUS=1
  wait_for "imaps 993" tls_greeting mailforge-dovecot 993 'a LOGOUT' '^\* OK' || STATUS=1
fi
if $COMPOSE config | grep -q 'SMTP_MODULE: "true"'; then
  wait_for "submissions 465" tls_greeting mailforge-postfix 465 QUIT '^220 ' || STATUS=1
fi
exit $STATUS

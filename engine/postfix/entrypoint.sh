#!/bin/sh
set -eu

: "${MAIL_HOSTNAME:?MAIL_HOSTNAME is required}"
: "${DB_READER_PASSWORD:?DB_READER_PASSWORD is required}"
export DB_HOST="${DB_HOST:-mailforge-postgres}"
export GATEWAY_HOST="${GATEWAY_HOST:-mailforge-gateway}"
export RSPAMD_HOST="${RSPAMD_HOST:-mailforge-rspamd}"
export DOVECOT_HOST="${DOVECOT_HOST:-mailforge-dovecot}"
SMTP_MODULE="${SMTP_MODULE:-false}"
INBOX_MODULE="${INBOX_MODULE:-false}"

SRC=/etc/mailforge/postfix
LE_DIR="/certs/live/$MAIL_HOSTNAME"
TLS_DIR=/etc/postfix/tls

mkdir -p "$TLS_DIR" /etc/postfix/pgsql /var/log/mail
if [ -f "$LE_DIR/fullchain.pem" ] && [ -f "$LE_DIR/privkey.pem" ]; then
  export TLS_CERT="$LE_DIR/fullchain.pem" TLS_KEY="$LE_DIR/privkey.pem"
else
  echo "mailforge: no Let's Encrypt certificate for $MAIL_HOSTNAME, using self-signed"
  if [ ! -f "$TLS_DIR/selfsigned.pem" ]; then
    openssl req -x509 -newkey rsa:2048 -nodes -days 825 -subj "/CN=$MAIL_HOSTNAME" \
      -keyout "$TLS_DIR/selfsigned.key" -out "$TLS_DIR/selfsigned.pem" 2>/dev/null
    chmod 600 "$TLS_DIR/selfsigned.key"
  fi
  export TLS_CERT="$TLS_DIR/selfsigned.pem" TLS_KEY="$TLS_DIR/selfsigned.key"
fi

if [ "$INBOX_MODULE" = "true" ]; then
  export VIRTUAL_DOMAINS="pgsql:/etc/postfix/pgsql/domains.cf"
  export VIRTUAL_MAILBOXES="pgsql:/etc/postfix/pgsql/mailboxes.cf"
  export VIRTUAL_ALIASES="pgsql:/etc/postfix/pgsql/aliases.cf"
else
  export VIRTUAL_DOMAINS="" VIRTUAL_MAILBOXES="" VIRTUAL_ALIASES=""
fi

VARS='$MAIL_HOSTNAME $TLS_CERT $TLS_KEY $GATEWAY_HOST $RSPAMD_HOST $DOVECOT_HOST $VIRTUAL_DOMAINS $VIRTUAL_MAILBOXES $VIRTUAL_ALIASES $DB_HOST $DB_READER_PASSWORD'
envsubst "$VARS" < "$SRC/main.cf" > /etc/postfix/main.cf
cp "$SRC/master.cf" /etc/postfix/master.cf
[ "$SMTP_MODULE" = "true" ] && cat "$SRC/master.smtp.cf" >> /etc/postfix/master.cf
[ "$INBOX_MODULE" = "true" ] && cat "$SRC/master.inbox.cf" >> /etc/postfix/master.cf
for f in "$SRC"/pgsql/*.cf; do
  envsubst "$VARS" < "$f" > "/etc/postfix/pgsql/$(basename "$f")"
done
chown root:postfix /etc/postfix/pgsql/*.cf
chmod 640 /etc/postfix/pgsql/*.cf

echo "$MAIL_HOSTNAME" > /etc/mailname
cp /etc/resolv.conf /etc/hosts /var/spool/postfix/etc/ 2>/dev/null || true
newaliases
postfix set-permissions >/dev/null 2>&1 || true
postfix check

touch /var/log/mail/postfix.log
tail -n0 -F /var/log/mail/postfix.log &

# First start can race the certbot container: if it ran on the self-signed
# certificate, restart (restart policy brings it back) once Let's Encrypt's appears.
if [ "${TLS_CERT#"$TLS_DIR"}" != "$TLS_CERT" ]; then
  (
    while sleep 300; do
      if [ -f "$LE_DIR/fullchain.pem" ] && [ -f "$LE_DIR/privkey.pem" ]; then
        echo "mailforge: Let's Encrypt certificate found, restarting to use it"
        kill 1
      fi
    done
  ) &
fi

# Reloads within 5 minutes when certbot issues or renews the certificate.
(
  last=$(cksum "$TLS_CERT" 2>/dev/null || true)
  while sleep 300; do
    now=$(cksum "$TLS_CERT" 2>/dev/null || true)
    if [ "$now" != "$last" ]; then
      echo "mailforge: certificate changed, reloading postfix"
      postfix reload >/dev/null 2>&1 || true
      last=$now
    fi
  done
) &

# Rotates the log the gateway tails.
(
  while sleep 86400; do
    postfix logrotate >/dev/null 2>&1 || true
  done
) &

echo "mailforge: postfix starting (smtp=$SMTP_MODULE, inbox=$INBOX_MODULE)"
exec "$@"

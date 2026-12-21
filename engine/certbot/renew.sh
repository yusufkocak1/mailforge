#!/bin/sh
set -eu

if [ -z "${CLOUDFLARE_API_TOKEN:-}" ] || [ -z "${CERTBOT_EMAIL:-}" ]; then
  echo "mailforge-certbot: CLOUDFLARE_API_TOKEN or CERTBOT_EMAIL is empty, mail services use a self-signed certificate"
  exec sleep infinity
fi

umask 077
printf 'dns_cloudflare_api_token = %s\n' "$CLOUDFLARE_API_TOKEN" > /tmp/cloudflare.ini

# RSA, not certbot's default ECDSA: Let's Encrypt's ECDSA chain is four
# certificates with two cross-signs, and some mail clients (Gmail on Android)
# drop the connection instead of building it. The marker makes an existing
# ECDSA certificate get reissued once; renewals keep key_type from its config.
KEY_TYPE=rsa
MARKER="/etc/letsencrypt/.mailforge-key-type-$MAIL_HOSTNAME"
if [ ! -f "/etc/letsencrypt/live/$MAIL_HOSTNAME/fullchain.pem" ] || [ "$(cat "$MARKER" 2>/dev/null)" != "$KEY_TYPE" ]; then
  certbot certonly --non-interactive --agree-tos -m "$CERTBOT_EMAIL" \
    --dns-cloudflare --dns-cloudflare-credentials /tmp/cloudflare.ini \
    --dns-cloudflare-propagation-seconds 30 \
    --key-type "$KEY_TYPE" --rsa-key-size 2048 \
    --cert-name "$MAIL_HOSTNAME" --force-renewal -d "$MAIL_HOSTNAME"
  echo "$KEY_TYPE" > "$MARKER"
fi

while :; do
  sleep 43200
  certbot renew --non-interactive --dns-cloudflare --dns-cloudflare-credentials /tmp/cloudflare.ini || true
done

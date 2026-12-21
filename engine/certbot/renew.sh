#!/bin/sh
set -eu

if [ -z "${CLOUDFLARE_API_TOKEN:-}" ] || [ -z "${CERTBOT_EMAIL:-}" ]; then
  echo "mailforge-certbot: CLOUDFLARE_API_TOKEN or CERTBOT_EMAIL is empty, mail services use a self-signed certificate"
  exec sleep infinity
fi

umask 077
printf 'dns_cloudflare_api_token = %s\n' "$CLOUDFLARE_API_TOKEN" > /tmp/cloudflare.ini

if [ ! -f "/etc/letsencrypt/live/$MAIL_HOSTNAME/fullchain.pem" ]; then
  certbot certonly --non-interactive --agree-tos -m "$CERTBOT_EMAIL" \
    --dns-cloudflare --dns-cloudflare-credentials /tmp/cloudflare.ini \
    --dns-cloudflare-propagation-seconds 30 -d "$MAIL_HOSTNAME"
fi

while :; do
  sleep 43200
  certbot renew --non-interactive --dns-cloudflare --dns-cloudflare-credentials /tmp/cloudflare.ini || true
done

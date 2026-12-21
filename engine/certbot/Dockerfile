# The renewal script is baked in, not bind-mounted: Jenkins runs in a container
# and talks to the host's Docker, so "./engine/certbot" would resolve to a path
# that does not exist on the host.
FROM certbot/dns-cloudflare:latest
COPY renew.sh /opt/mailforge/renew.sh
ENTRYPOINT ["/bin/sh", "/opt/mailforge/renew.sh"]

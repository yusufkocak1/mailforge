FROM ubuntu:24.04

RUN set -eux; \
    echo "postfix postfix/main_mailer_type select No configuration" | debconf-set-selections; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
        postfix postfix-pgsql ca-certificates openssl netcat-openbsd gettext-base tzdata; \
    rm -rf /var/lib/apt/lists/*

COPY main.cf master.cf master.smtp.cf master.inbox.cf /etc/mailforge/postfix/
COPY pgsql/ /etc/mailforge/postfix/pgsql/
COPY entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

EXPOSE 25 465 587
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
CMD ["postfix", "start-fg"]

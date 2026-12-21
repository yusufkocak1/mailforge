FROM ubuntu:24.04

RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
        dovecot-core dovecot-imapd dovecot-lmtpd dovecot-pgsql ca-certificates openssl gettext-base tzdata; \
    rm -rf /var/lib/apt/lists/* /etc/dovecot/conf.d; \
    groupadd -g 5000 vmail; \
    useradd -u 5000 -g vmail -d /var/mail -s /usr/sbin/nologin vmail

COPY dovecot.conf dovecot-sql.conf.ext /etc/mailforge/dovecot/
COPY entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

EXPOSE 24 993
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
CMD ["dovecot", "-F"]

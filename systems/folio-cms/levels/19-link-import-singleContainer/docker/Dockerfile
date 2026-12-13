ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update && apt-get install -y --no-install-recommends nginx \
    && rm -rf /var/lib/apt/lists/* \
    && printf '%s\n' \
      '<Directory /var/www/html/internal>' \
      '  SetHandler default-handler' \
      '  php_admin_flag engine off' \
      '  Require all granted' \
      '</Directory>' \
      > /etc/apache2/conf-available/folio-internal.conf \
    && a2enconf folio-internal >/dev/null 2>&1 \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php login.php/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/19-link-import/src/ /var/www/html/
COPY levels/19-link-import-singleContainer/docker/nginx.conf /etc/nginx/nginx.conf
COPY levels/19-link-import-singleContainer/docker/partner/ /srv/partner/
COPY levels/19-link-import/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
COPY levels/19-link-import-singleContainer/docker/docker-entrypoint.sh /usr/local/bin/platform-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint /usr/local/bin/platform-entrypoint \
    && chmod -R a+rX /var/www/html /srv/partner

ENV LAB_VAR=/var/www/html/var
EXPOSE 8000
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

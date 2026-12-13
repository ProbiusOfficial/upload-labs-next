ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends python3 >/dev/null \
    && rm -rf /var/lib/apt/lists/*

RUN printf '%s\n' \
      '<Directory /var/www/html/site>' \
      '  SetHandler default-handler' \
      '  php_admin_flag engine off' \
      '  Require all granted' \
      '</Directory>' \
      > /etc/apache2/conf-available/folio-site.conf \
    && a2enconf folio-site >/dev/null 2>&1 \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php index.html/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/25-directory-sync/src/ /var/www/html/
COPY levels/25-directory-sync/docker/sync.py /usr/local/bin/folio-sync.py
COPY levels/25-directory-sync/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint /usr/local/bin/folio-sync.py \
    && chmod -R a+rX /var/www/html

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

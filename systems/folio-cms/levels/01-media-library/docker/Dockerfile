ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN a2enmod rewrite headers >/dev/null 2>&1 || true \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex dashboard.php index.php/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/01-media-library/src/*.php /var/www/html/
COPY levels/01-media-library/src/seed/ /var/www/seed-media/
COPY levels/01-media-library/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html /var/www/seed-media

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

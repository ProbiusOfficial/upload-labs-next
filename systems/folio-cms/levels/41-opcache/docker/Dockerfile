ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN printf '%s\n' \
      'opcache.enable=1' \
      'opcache.file_cache=/var/www/html/cache' \
      'opcache.validate_timestamps=0' \
      'opcache.file_cache_consistency_checks=0' \
      > /usr/local/etc/php/conf.d/zz-folio-opcache.ini \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/41-opcache/src/ /var/www/html/
COPY levels/41-opcache/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

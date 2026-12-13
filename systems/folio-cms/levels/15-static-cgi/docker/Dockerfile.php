ARG BASE=docker.m.daocloud.io/library/php:8.3-fpm
FROM ${BASE}

COPY shell/ /var/www/html/_folio/
COPY levels/15-static-cgi/src/ /var/www/html/
COPY levels/15-static-cgi/docker/php-entrypoint.sh /usr/local/bin/folio-php-entrypoint
RUN chmod 755 /usr/local/bin/folio-php-entrypoint \
    && chmod -R a+rX /var/www/html

EXPOSE 9000
ENTRYPOINT ["/usr/local/bin/folio-php-entrypoint"]
CMD ["php-fpm"]

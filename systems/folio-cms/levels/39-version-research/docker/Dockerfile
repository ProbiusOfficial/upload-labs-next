ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

COPY shell/ /var/www/html/_folio/
COPY levels/39-version-research/src/ /var/www/html/
COPY levels/39-version-research/src/materials/ /srv/materials/
COPY levels/39-version-research/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html /srv/materials

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

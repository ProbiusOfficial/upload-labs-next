ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update && apt-get install -y --no-install-recommends python3 \
    && rm -rf /var/lib/apt/lists/* \
    && a2enmod rewrite headers >/dev/null 2>&1 || true
RUN sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/09-feedback/src/ /var/www/html/
COPY levels/09-feedback/src/seed/ /var/www/seed-media/
COPY levels/09-feedback/docker/waf.py /opt/waf.py
COPY levels/09-feedback/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
COPY levels/09-feedback-singleContainer/docker/entrypoint.sh /usr/local/bin/platform-entrypoint
RUN chmod 755 /usr/local/bin/platform-entrypoint /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html /var/www/seed-media
ENV BACKEND_HOST=127.0.0.1 BACKEND_PORT=80
EXPOSE 8000
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

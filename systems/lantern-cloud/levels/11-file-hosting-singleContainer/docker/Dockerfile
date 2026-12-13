ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update && apt-get install -y --no-install-recommends nodejs \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /srv/sites /data/objects \
    && rm -rf /var/www/html \
    && ln -s /srv/sites /var/www/html

COPY shell/ /app/_lantern/
COPY levels/11-file-hosting/src/ /app/
COPY edge/entrypoint.sh /usr/local/bin/lab-edge-entrypoint
COPY levels/11-file-hosting-singleContainer/docker/entrypoint.sh /usr/local/bin/platform-entrypoint
COPY levels/11-file-hosting-singleContainer/docker/gateway.js /opt/gateway.js
RUN sed -i 's/^const PORT = 8080;/const PORT = 8090;/' /app/server.js \
    && chmod 755 /usr/local/bin/lab-edge-entrypoint /usr/local/bin/platform-entrypoint \
    && chmod -R a+rX /app

ENV EDGE_PUBLIC_URL=/
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

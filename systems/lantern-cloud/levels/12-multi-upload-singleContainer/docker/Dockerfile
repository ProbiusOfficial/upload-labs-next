ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update && apt-get install -y --no-install-recommends nodejs npm \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /srv/sites /data/batches \
    && rm -rf /var/www/html \
    && ln -s /srv/sites /var/www/html

COPY shell/ /app/_lantern/
COPY levels/12-multi-upload/src/ /app/
RUN cd /app && npm ci --omit=dev --no-audit --no-fund \
    && sed -i 's/^const PORT = 8080;/const PORT = 8090;/' /app/server.js

COPY edge/entrypoint.sh /usr/local/bin/lab-edge-entrypoint
COPY levels/12-multi-upload-singleContainer/docker/entrypoint.sh /usr/local/bin/platform-entrypoint
COPY levels/12-multi-upload-singleContainer/docker/gateway.js /opt/gateway.js
RUN chmod 755 /usr/local/bin/lab-edge-entrypoint /usr/local/bin/platform-entrypoint \
    && chmod -R a+rX /app

ENV EDGE_PUBLIC_URL=/
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

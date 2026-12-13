ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN apt-get update && apt-get install -y --no-install-recommends nginx libnginx-mod-http-js nodejs \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /srv/sites /data/chunks \
    && rm -rf /var/www/html \
    && ln -s /srv/sites /var/www/html

COPY shell/ /app/_lantern/
COPY levels/13-chunked-upload/src/ /app/
RUN sed -i 's/^const PORT = 8080;/const PORT = 8090;/' /app/server.js

COPY edge/entrypoint.sh /usr/local/bin/lab-edge-entrypoint
COPY levels/13-chunked-upload-singleContainer/docker/entrypoint.sh /usr/local/bin/platform-entrypoint
COPY levels/13-chunked-upload-singleContainer/docker/nginx.conf /etc/nginx/nginx.conf
COPY levels/13-chunked-upload/docker/nginx/gate.js /etc/nginx/gate.js
RUN chmod 755 /usr/local/bin/lab-edge-entrypoint /usr/local/bin/platform-entrypoint \
    && chmod -R a+rX /app

ENV EDGE_PUBLIC_URL=/
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

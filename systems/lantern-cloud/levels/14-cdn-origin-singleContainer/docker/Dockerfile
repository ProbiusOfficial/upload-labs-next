ARG BASE=node:22-alpine
FROM ${BASE}

RUN apk add --no-cache nginx \
    && mkdir -p /srv/cache /srv/private /app/_lantern

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/14-cdn-origin/src/ /app/
COPY levels/14-cdn-origin-singleContainer/docker/nginx.conf /etc/nginx/nginx.conf
COPY levels/14-cdn-origin-singleContainer/docker/entrypoint.sh /usr/local/bin/platform-entrypoint
RUN sed -i 's/^const PORT = 8080;/const PORT = 8090;/' /app/server.js \
    && chmod 755 /usr/local/bin/platform-entrypoint \
    && chmod -R a+rX /app

ENV CDN_PUBLIC_URL=/cdn-edge
EXPOSE 80
ENTRYPOINT ["/usr/local/bin/platform-entrypoint"]

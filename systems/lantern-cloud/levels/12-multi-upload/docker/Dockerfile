FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/12-multi-upload/src/ /app/
RUN cd /app && npm ci --omit=dev --no-audit --no-fund \
    && mkdir -p /srv/sites /data/batches \
    && chmod -R a+rX /app

EXPOSE 8080
CMD ["node", "/app/server.js"]

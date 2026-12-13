FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/11-file-hosting/src/ /app/
RUN mkdir -p /data/objects /srv/sites \
    && chmod -R a+rX /app

EXPOSE 8080 8081
CMD ["node", "/app/server.js"]

FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/13-chunked-upload/src/ /app/
RUN mkdir -p /srv/sites /data/chunks \
    && chmod -R a+rX /app

EXPOSE 8080
CMD ["node", "/app/server.js"]

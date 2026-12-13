FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/14-cdn-origin/src/ /app/
RUN mkdir -p /srv/cache \
    && chmod -R a+rX /app

EXPOSE 8080
CMD ["node", "/app/server.js"]

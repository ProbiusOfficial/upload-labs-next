FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/44-svg-thumb/src/ /app/
COPY levels/44-svg-thumb/docker/docker-entrypoint.sh /usr/local/bin/lantern-entrypoint
RUN chmod 755 /usr/local/bin/lantern-entrypoint \
    && chmod -R a+rX /app

EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/lantern-entrypoint"]
CMD ["node", "/app/server.js"]

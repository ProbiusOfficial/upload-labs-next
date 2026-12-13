FROM node:22-alpine

WORKDIR /app
COPY shell/ /app/_lantern/
COPY levels/10-avatar-upload/src/ /app/
COPY levels/10-avatar-upload/docker/docker-entrypoint.sh /usr/local/bin/lantern-entrypoint
RUN chmod 755 /usr/local/bin/lantern-entrypoint \
    && chmod -R a+rX /app

EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/lantern-entrypoint"]
CMD ["node", "/app/server.js"]

FROM golang:1.25-alpine AS build

ENV GOPROXY=https://mirrors.aliyun.com/goproxy/,direct \
    GOSUMDB=off

WORKDIR /src
COPY levels/31-config-snapshot/src/ /src/
RUN gofmt -w /src && go mod tidy && CGO_ENABLED=0 GOOS=linux go build -trimpath -ldflags="-s -w" -o /out/loom-server .
COPY levels/31-config-snapshot/src/seed/forge/ /forge/
RUN gofmt -w /forge && cd /forge && CGO_ENABLED=0 GOOS=linux go build -trimpath -ldflags="-s -w" -o /out/loom-forge .

FROM golang:1.25-alpine
RUN apk add --no-cache su-exec     && adduser -D -u 10001 loom     && mkdir -p /data/loom /home/loom     && chown -R loom:loom /data/loom /home/loom
WORKDIR /app
COPY shell/ /app/_loom/
COPY --from=build /out/loom-server /usr/local/bin/loom-server
COPY --from=build /out/loom-forge /usr/local/bin/loom-forge
COPY levels/31-config-snapshot/src/templates/ /app/templates/
COPY levels/31-config-snapshot/docker/docker-entrypoint.sh /usr/local/bin/loom-entrypoint
RUN chmod 755 /usr/local/bin/loom-entrypoint     && chmod 755 /usr/local/bin/loom-server /usr/local/bin/loom-forge     && chmod -R a+rX /app
ENV HOME=/home/loom     GOCACHE=/tmp/go-build-cache
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/loom-entrypoint"]
CMD ["loom-server"]

FROM rust:1-slim AS build
WORKDIR /src
COPY levels/27-ingest-scan/src/ /src/
RUN cargo build --release
WORKDIR /refcheck
COPY levels/27-ingest-scan/src/refcheck/ /refcheck/
RUN cargo build --release

FROM rust:1-slim
RUN useradd -m -u 10001 ingot \
    && mkdir -p /data/ingot \
    && chown -R ingot:ingot /data/ingot
WORKDIR /app
COPY shell/ /app/_shell/
COPY --from=build /src/target/release/ingot-app /usr/local/bin/ingot-app
COPY --from=build /refcheck/target/release/ingot-refcheck /usr/local/bin/ingot-refcheck
COPY levels/27-ingest-scan/docker/docker-entrypoint.sh /usr/local/bin/ingot-entrypoint
RUN chmod 755 /usr/local/bin/ingot-entrypoint /usr/local/bin/ingot-app /usr/local/bin/ingot-refcheck \
    && chmod -R a+rX /app
ENV INGOT_DATA=/data/ingot
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/ingot-entrypoint"]
CMD ["ingot-app", "serve"]

FROM rust:1-slim AS build
WORKDIR /src
COPY levels/28-index-rebuild/src/ /src/
RUN cargo build --release
WORKDIR /gate
COPY levels/28-index-rebuild/src/gate/ /gate/
RUN cargo build --release

FROM rust:1-slim
RUN useradd -m -u 10001 ingot \
    && mkdir -p /data/ingot \
    && chown -R ingot:ingot /data/ingot
WORKDIR /app
COPY shell/ /app/_shell/
COPY --from=build /src/target/release/ingot-index /usr/local/bin/ingot-index
COPY --from=build /gate/target/release/ingot-gate /usr/local/bin/ingot-gate
COPY levels/28-index-rebuild/docker/docker-entrypoint.sh /usr/local/bin/ingot-entrypoint
RUN chmod 755 /usr/local/bin/ingot-entrypoint /usr/local/bin/ingot-index /usr/local/bin/ingot-gate \
    && chmod -R a+rX /app
ENV INGOT_DATA=/data/ingot
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/ingot-entrypoint"]
CMD ["ingot-index", "serve"]

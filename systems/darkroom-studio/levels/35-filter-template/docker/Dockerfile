FROM debian:bookworm-slim
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends ruby ruby-dev imagemagick librsvg2-bin fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
RUN gem install mini_magick -v 5.4.1 --no-document
RUN useradd -m -u 10002 darkroom
WORKDIR /app
COPY shell/ /app/_shell/
COPY levels/35-filter-template/src/ /app/
COPY levels/35-filter-template/src/policy/ /opt/darkroom/policy/
COPY levels/35-filter-template/docker/docker-entrypoint.sh /usr/local/bin/darkroom-entrypoint
RUN chmod 755 /usr/local/bin/darkroom-entrypoint \
    && chmod -R a+rX /app /opt/darkroom
ENV DARKROOM_DATA=/data/darkroom
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/darkroom-entrypoint"]

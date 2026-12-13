FROM python:3.13-slim
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends ghostscript \
    && rm -rf /var/lib/apt/lists/*
RUN useradd -m -u 10005 arena
WORKDIR /app
COPY shell/ /app/_shell/
COPY levels/43-final-exam-singleContainer/src/ /app/
COPY levels/43-final-exam-singleContainer/docker/docker-entrypoint.sh /usr/local/bin/arena-entrypoint
RUN chmod 755 /usr/local/bin/arena-entrypoint \
    && chmod -R a+rX /app
ENV ARENA_DATA=/data/arena
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/arena-entrypoint"]

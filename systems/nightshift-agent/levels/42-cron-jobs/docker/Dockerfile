FROM python:3.13-slim
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends cron \
    && rm -rf /var/lib/apt/lists/*
RUN useradd -m -u 10003 nightshift
WORKDIR /app
COPY shell/ /app/_shell/
COPY levels/42-cron-jobs/src/ /app/
COPY levels/42-cron-jobs/docker/docker-entrypoint.sh /usr/local/bin/nightshift-entrypoint
RUN chmod 755 /usr/local/bin/nightshift-entrypoint /app/syncd.sh \
    && chmod -R a+rX /app
ENV NIGHTSHIFT_DATA=/data/nightshift
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/nightshift-entrypoint"]

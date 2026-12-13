FROM python:3.13-slim
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update -qq \
    && apt-get install -y -qq --no-install-recommends ghostscript \
    && rm -rf /var/lib/apt/lists/*
RUN useradd -m -u 10004 prism
WORKDIR /app
COPY shell/ /app/_shell/
COPY levels/37-outbound-share-singleContainer/src/prism.py /app/prism.py
COPY levels/37-outbound-share-singleContainer/docker/gateway.py /app/gateway.py
COPY levels/37-outbound-share-singleContainer/docker/entrypoint.sh /usr/local/bin/prism-entrypoint
RUN chmod 755 /usr/local/bin/prism-entrypoint \
    && chmod -R a+rX /app
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/prism-entrypoint"]

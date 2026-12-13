ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

COPY edge/entrypoint.sh /usr/local/bin/lab-edge-entrypoint
RUN chmod 755 /usr/local/bin/lab-edge-entrypoint

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/lab-edge-entrypoint"]
CMD ["apache2-foreground"]

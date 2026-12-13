ARG BASE=docker.m.daocloud.io/library/nginx:alpine
FROM ${BASE}

COPY levels/19-link-import/docker/partner/nginx.conf /etc/nginx/nginx.conf
COPY levels/19-link-import/docker/partner/index.html /srv/index.html
COPY levels/19-link-import/docker/partner/cover.svg /srv/cover.svg
RUN chmod -R a+rX /srv

EXPOSE 8080

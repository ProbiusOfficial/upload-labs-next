ARG HTTPD_SRC=httpd:2.4.49
ARG BASE=docker.m.daocloud.io/library/php:8.3-fpm

FROM ${HTTPD_SRC} AS httpd
FROM ${BASE}

# 保留真实 Apache 2.4.49 二进制；把 buster 运行库放在私有目录，避免影响 PHP。
COPY --from=httpd /usr/local/apache2 /usr/local/apache2
COPY --from=httpd /lib/x86_64-linux-gnu/libpcre.so.3 /opt/httpd-compat/
COPY --from=httpd /usr/lib/x86_64-linux-gnu/libapr-1.so.0 /opt/httpd-compat/
COPY --from=httpd /usr/lib/x86_64-linux-gnu/libaprutil-1.so.0 /opt/httpd-compat/
COPY --from=httpd /lib/x86_64-linux-gnu/libuuid.so.1 /opt/httpd-compat/
COPY --from=httpd /lib/x86_64-linux-gnu/libcrypt.so.1 /opt/httpd-compat/
COPY --from=httpd /lib/x86_64-linux-gnu/libexpat.so.1 /opt/httpd-compat/

RUN sed -i \
      -e 's|^User daemon|User www-data|' \
      -e 's|^Group daemon|Group www-data|' \
      -e 's|^DocumentRoot "/usr/local/apache2/htdocs"|DocumentRoot "/var/www/html"|' \
      -e 's|^<Directory "/usr/local/apache2/htdocs">|<Directory "/var/www/html">|' \
      -e 's|#LoadModule cgi_module|LoadModule cgi_module|' \
      -e 's|#LoadModule proxy_module|LoadModule proxy_module|' \
      -e 's|#LoadModule proxy_fcgi_module|LoadModule proxy_fcgi_module|' \
      -e 's|ScriptAlias /cgi-bin/ "/usr/local/apache2/cgi-bin/"|ScriptAlias /cgi-bin/ "/srv/folio/cgi-bin/"|' \
      -e 's|<Directory "/usr/local/apache2/cgi-bin">|<Directory "/srv/folio/cgi-bin">|' \
      -e 's|    Options None|    Options +ExecCGI|' \
      /usr/local/apache2/conf/httpd.conf \
    && printf '\nInclude conf/extra/folio.conf\n' >> /usr/local/apache2/conf/httpd.conf \
    && mkdir -p /var/www/html /srv/folio/cgi-bin /srv/folio/static /run/php \
    && sed -i 's|^listen = .*|listen = 127.0.0.1:9000|' /usr/local/etc/php-fpm.d/www.conf

COPY shell/ /var/www/html/_folio/
COPY levels/15-static-cgi/src/ /var/www/html/
COPY levels/15-static-cgi-singleContainer/docker/folio.conf /usr/local/apache2/conf/extra/folio.conf
COPY levels/15-static-cgi-singleContainer/docker/entrypoint.sh /usr/local/bin/folio-single-entrypoint
COPY levels/15-static-cgi-singleContainer/docker/httpd-wrapper.sh /usr/local/bin/httpd-2.4.49
RUN chmod 755 /usr/local/bin/folio-single-entrypoint /usr/local/bin/httpd-2.4.49 \
    && chmod -R a+rX /var/www/html \
    && chown -R www-data:www-data /var/www/html /srv/folio/static /srv/folio/cgi-bin

ENV LAB_VAR=/var/www/html/var
EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-single-entrypoint"]

ARG BASE=httpd:2.4.49
FROM ${BASE}

RUN sed -i \
      -e 's|^DocumentRoot "/usr/local/apache2/htdocs"|DocumentRoot "/var/www/html"|' \
      -e 's|^<Directory "/usr/local/apache2/htdocs">|<Directory "/var/www/html">|' \
      -e 's|#LoadModule cgi_module|LoadModule cgi_module|' \
      -e 's|#LoadModule proxy_module|LoadModule proxy_module|' \
      -e 's|#LoadModule proxy_fcgi_module|LoadModule proxy_fcgi_module|' \
      -e 's|ScriptAlias /cgi-bin/ "/usr/local/apache2/cgi-bin/"|ScriptAlias /cgi-bin/ "/srv/folio/cgi-bin/"|' \
      -e 's|<Directory "/usr/local/apache2/cgi-bin">|<Directory "/srv/folio/cgi-bin">|' \
      -e 's|    Options None|    Options +ExecCGI|' \
      conf/httpd.conf \
    && printf '\nInclude conf/extra/folio.conf\n' >> conf/httpd.conf \
    && mkdir -p /var/www/html /srv/folio/cgi-bin /srv/folio/static \
    && touch /var/www/html/index.php /var/www/html/upload.php /var/www/html/healthz.php \
    && chmod -R a+rX /var/www/html

COPY levels/15-static-cgi/docker/folio.conf /usr/local/apache2/conf/extra/folio.conf
COPY levels/15-static-cgi/docker/web-entrypoint.sh /usr/local/bin/folio-web-entrypoint
RUN chmod 755 /usr/local/bin/folio-web-entrypoint

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-web-entrypoint"]
CMD ["httpd-foreground"]

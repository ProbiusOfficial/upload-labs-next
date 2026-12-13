ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN a2enmod rewrite headers >/dev/null 2>&1 || true \
    && printf '<Directory /var/www/html/plugins>\n  AllowOverride All\n</Directory>\n' > /etc/apache2/conf-available/folio-plugins.conf \
    && a2enconf folio-plugins >/dev/null 2>&1 \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php dashboard.php/' /etc/apache2/mods-enabled/dir.conf

COPY shell/ /var/www/html/_folio/
COPY levels/03-plugin-config/src/ /var/www/html/
COPY levels/03-plugin-config/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint && chmod -R a+rX /var/www/html

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

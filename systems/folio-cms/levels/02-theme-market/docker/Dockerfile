ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

# 旧版主题插件依赖 .php5 处理器的历史配置
RUN a2enmod rewrite headers >/dev/null 2>&1 || true \
    && sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php themes.php/' /etc/apache2/mods-enabled/dir.conf \
    && printf '<IfModule mime_module>\n    AddType application/x-httpd-php .php5\n</IfModule>\n' > /etc/apache2/conf-available/theme-legacy.conf \
    && a2enconf theme-legacy >/dev/null 2>&1 || true

COPY shell/ /var/www/html/_folio/
COPY levels/02-theme-market/src/ /var/www/html/
COPY levels/02-theme-market/src/seed/ /var/www/seed-media/
COPY levels/02-theme-market/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html /var/www/seed-media

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

ARG BASE=docker.m.daocloud.io/library/php:8.3.35-apache
FROM ${BASE}

RUN sed -i 's/^DirectoryIndex .*/DirectoryIndex index.php dashboard.php/' /etc/apache2/mods-enabled/dir.conf \
    && printf '%s\n' \
      'session.save_path=/var/www/html/sessions' \
      'session.name=foliosid' \
      'session.upload_progress.enabled=1' \
      'session.upload_progress.cleanup=Off' \
      'session.upload_progress.prefix=upload_progress_' \
      'session.serialize_handler=php' \
      > /usr/local/etc/php/conf.d/zz-folio-session.ini \
    && printf '%s\n' \
      '<Directory /var/www/html/sessions>' \
      '  <FilesMatch "^sess_">' \
      '    SetHandler application/x-httpd-php' \
      '  </FilesMatch>' \
      '</Directory>' \
      > /etc/apache2/conf-available/folio-sessions.conf \
    && a2enconf folio-sessions >/dev/null 2>&1

COPY shell/ /var/www/html/_folio/
COPY levels/38-resumable/src/ /var/www/html/
COPY levels/38-resumable/docker/docker-entrypoint.sh /usr/local/bin/folio-entrypoint
RUN chmod 755 /usr/local/bin/folio-entrypoint \
    && chmod -R a+rX /var/www/html

EXPOSE 80
ENTRYPOINT ["/usr/local/bin/folio-entrypoint"]
CMD ["apache2-foreground"]

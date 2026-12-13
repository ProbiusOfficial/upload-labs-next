FROM tomcat:9.0-jdk17-temurin

ENV CATALINA_HOME=/usr/local/tomcat
RUN rm -rf "${CATALINA_HOME}/webapps/"*

WORKDIR /src
COPY shell/ /src/shell/
COPY levels/17A-ticket-attach/src/ /src/app/

RUN mkdir -p "${CATALINA_HOME}/webapps/ROOT/WEB-INF/classes" \
    && cp -r /src/app/web/. "${CATALINA_HOME}/webapps/ROOT/" \
    && cp -r /src/shell/assets "${CATALINA_HOME}/webapps/ROOT/assets" \
    && find /src -name '*.java' > /tmp/sources.txt \
    && javac -encoding UTF-8 -cp "${CATALINA_HOME}/lib/servlet-api.jar" \
       -d "${CATALINA_HOME}/webapps/ROOT/WEB-INF/classes" @/tmp/sources.txt \
    && rm -rf /src \
    && chmod -R a+rX "${CATALINA_HOME}/webapps/ROOT"

COPY levels/17A-ticket-attach/docker/docker-entrypoint.sh /usr/local/bin/anvil-entrypoint
RUN chmod 755 /usr/local/bin/anvil-entrypoint

EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/anvil-entrypoint"]
CMD ["catalina.sh", "run"]

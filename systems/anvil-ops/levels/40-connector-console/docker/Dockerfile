FROM tomcat:9.0-jdk17-temurin

ENV CATALINA_HOME=/usr/local/tomcat
RUN rm -rf "${CATALINA_HOME}/webapps/"*

WORKDIR /src
COPY shell/ /src/shell/
COPY levels/40-connector-console/src/ /src/app/
COPY levels/40-connector-console/src/seed/ /opt/anvil/seed/

# Host 扫描间隔 1 秒：连接器目录部署/清理能在探测窗口内完成
RUN sed -i 's#<Host name="localhost"#<Host name="localhost" backgroundProcessorDelay="1"#' "${CATALINA_HOME}/conf/server.xml" \
    && mkdir -p "${CATALINA_HOME}/webapps/ROOT/WEB-INF/classes" \
       "${CATALINA_HOME}/webapps/ROOT/manager/css" \
    && cp -r /src/app/web/. "${CATALINA_HOME}/webapps/ROOT/" \
    && cp /src/shell/assets/manager.css "${CATALINA_HOME}/webapps/ROOT/manager/css/manager.css" \
    && find /src -name '*.java' > /tmp/sources.txt \
    && javac -encoding UTF-8 -cp "${CATALINA_HOME}/lib/*" \
       -d "${CATALINA_HOME}/webapps/ROOT/WEB-INF/classes" @/tmp/sources.txt \
    && rm -rf /src \
    && chmod -R a+rX "${CATALINA_HOME}/webapps/ROOT" /opt/anvil

COPY levels/40-connector-console/docker/docker-entrypoint.sh /usr/local/bin/anvil-entrypoint
RUN chmod 755 /usr/local/bin/anvil-entrypoint

EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/anvil-entrypoint"]
CMD ["catalina.sh", "run"]

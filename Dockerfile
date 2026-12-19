FROM debian:bookworm-slim AS base
ADD --checksum=sha256:dd4765b45d9f1fc319a6e5be0bbc79371582daa8fd77872d51072f16deca2625 https://cdn.azul.com/zulu/bin/zulu6.22.0.3-jdk6.0.119-linux_x64.tar.gz /tmp/zulu6.22.0.3-jdk6.0.119-linux_x64.tar.gz
ADD --checksum=sha256:649ec210dad0fce0adb4049ca0fce35870f64e67a414eed0d24dacb1ae2c194e https://repo.maven.apache.org/maven2/org/eclipse/jetty/jetty-distribution/7.6.21.v20160908/jetty-distribution-7.6.21.v20160908.tar.gz /tmp/jetty.tar.gz
ADD --checksum=sha256:97a76af8b8fd2001d1cff02ae391ed661eaee8c4f3104965bb28388c832bb0c9 https://cdn.mysql.com/archives/mysql-5.1/mysql-5.1.73-linux-x86_64-glibc23.tar.gz /tmp/mysql-5.1.73-linux-x86_64-glibc23.tar.gz
ADD --checksum=sha256:5bba9ff50e5e637a0996a730619dee19ccae274883a4d28c890d945252bb0e12 https://repo.maven.apache.org/maven2/mysql/mysql-connector-java/5.1.49/mysql-connector-java-5.1.49.jar /tmp/mysql-connector-java-5.1.49.jar
FROM debian:bookworm-slim
RUN --mount=from=base,source=/tmp,target=/tmp mkdir /jdk /jetty /mysql /app /server && \
    tar xf /tmp/zulu* -C /jdk --strip-components=1 && \
    tar xf /tmp/jetty.tar.gz -C /jetty --strip-components=1 --wildcards '*/lib/*' && \
    tar xf /tmp/mysql*gz -C /mysql --strip-components=1 --wildcards "*/bin/mysqld" "*/bin/my_print_defaults" "*/bin/resolveip" "*/scripts/*" "*/share/*" && \
    cp /tmp/*.jar /jetty/lib/ && chmod -R a+rX /jetty && /mysql/bin/mysqld --version && /jdk/bin/java -version
ENV JAVA_HOME=/jdk
RUN mkdir /data && chown 10001 /data
COPY --chmod=644 db/init.sql start.sh /
RUN --mount=type=bind,target=/project cp -r /project/web/. /app/ && chmod -R a+rX /app && \
    mkdir -p /app/WEB-INF/classes && \
    /jdk/bin/javac -encoding UTF-8 -cp '/jetty/lib/*' -d /server /project/server/JettyMain.java && \
    /jdk/bin/javac -encoding UTF-8 -cp '/jetty/lib/*' -d /app/WEB-INF/classes /project/src/yzr/*.java
USER 10001
CMD ["sh","/start.sh"]

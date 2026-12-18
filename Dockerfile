FROM debian:bookworm-slim AS base
ADD --checksum=sha256:dd4765b45d9f1fc319a6e5be0bbc79371582daa8fd77872d51072f16deca2625 https://cdn.azul.com/zulu/bin/zulu6.22.0.3-jdk6.0.119-linux_x64.tar.gz /tmp/zulu6.22.0.3-jdk6.0.119-linux_x64.tar.gz
ADD --checksum=sha256:35249a4b40f41fb5f602f5602142d59faaa96dc1567df807d108d4d2b942e2f0 https://archive.apache.org/dist/tomcat/tomcat-6/v6.0.53/bin/apache-tomcat-6.0.53.tar.gz /tmp/apache-tomcat-6.0.53.tar.gz
ADD --checksum=sha256:97a76af8b8fd2001d1cff02ae391ed661eaee8c4f3104965bb28388c832bb0c9 https://downloads.mysql.com/archives/get/p/23/file/mysql-5.1.73-linux-x86_64-glibc23.tar.gz /tmp/mysql-5.1.73-linux-x86_64-glibc23.tar.gz
ADD --checksum=sha256:5bba9ff50e5e637a0996a730619dee19ccae274883a4d28c890d945252bb0e12 https://repo.maven.apache.org/maven2/mysql/mysql-connector-java/5.1.49/mysql-connector-java-5.1.49.jar /tmp/mysql-connector-java-5.1.49.jar
FROM debian:bookworm-slim
RUN --mount=from=base,source=/tmp,target=/tmp mkdir /jdk /tom /mysql && tar xf /tmp/zulu* -C /jdk --strip-components=1 && tar xf /tmp/apache* -C /tom --strip-components=1 && tar xf /tmp/mysql*gz -C /mysql --strip-components=1 --wildcards "*/bin/mysqld" "*/bin/my_print_defaults" "*/bin/resolveip" "*/scripts/*" "*/share/*" && cp /tmp/*.jar /tom/lib/ && rm -rf /tom/webapps/* && mkdir /tom/webapps/ROOT && sed -i 's/port="8005"/port="-1"/; /port="8009"/d; s/port="8080"/port="8080" URIEncoding="UTF-8"/' /tom/conf/server.xml && ldd /mysql/bin/mysqld && /mysql/bin/mysqld --version && /jdk/bin/java -version
ENV JAVA_HOME=/jdk
RUN chmod 644 /tom/lib/*.jar && mkdir /data && chown 10001 /data /tom/logs /tom/work /tom/temp
COPY --chmod=644 db/init.sql start.sh /
RUN --mount=type=bind,target=/project chmod -R a+rX /tom/conf && cp -r /project/web/. /tom/webapps/ROOT/ && chmod -R a+rX /tom/webapps/ROOT && mkdir -p /tom/webapps/ROOT/WEB-INF/classes && /jdk/bin/javac -encoding UTF-8 -cp '/tom/lib/*' -d /tom/webapps/ROOT/WEB-INF/classes /project/src/*.java
USER 10001
CMD ["sh","/start.sh"]

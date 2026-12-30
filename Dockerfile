# Stage 1: Build standard WAR with Maven
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests clean package

# Stage 2: Run on official Apache Tomcat 11 (Jakarta Servlet 6.0+)
FROM tomcat:11.0-jdk25
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/astu-marketplace.war /usr/local/tomcat/webapps/ROOT.war

# Create uploads directory
RUN mkdir -p /app/uploads
ENV UPLOAD_DIR=/app/uploads

EXPOSE 8080
CMD sh -c 'sed -i "s/port=\"8080\"/port=\"${PORT:-8080}\"/g" /usr/local/tomcat/conf/server.xml && exec catalina.sh run'
RUN sed -i 's/1catalina.org.apache.juli.AsyncFileHandler, 2localhost.org.apache.juli.AsyncFileHandler, 3manager.org.apache.juli.AsyncFileHandler, 4host-manager.org.apache.juli.AsyncFileHandler, java.util.logging.ConsoleHandler/java.util.logging.ConsoleHandler/g' /usr/local/tomcat/conf/logging.properties \
    && sed -i 's/org.apache.catalina.core.ContainerBase.\[Catalina\].\[localhost\].handlers = 2localhost.org.apache.juli.AsyncFileHandler/org.apache.catalina.core.ContainerBase.[Catalina].[localhost].handlers = java.util.logging.ConsoleHandler/g' /usr/local/tomcat/conf/logging.properties
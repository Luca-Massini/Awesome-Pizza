FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
ARG MODULE
COPY pom.xml .
COPY command-core command-core
COPY orders-service orders-service
COPY kitchen-service kitchen-service
RUN mvn -B -q -pl "${MODULE}" -am -DskipTests package && \
    cp "${MODULE}/target/${MODULE}-0.0.1-SNAPSHOT.jar" /application.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S pizza && adduser -S pizza -G pizza
WORKDIR /app
COPY --from=build /application.jar app.jar
USER pizza
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

# syntax=docker/dockerfile:1

FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --system baitbox && useradd --system --gid baitbox --home /app baitbox
COPY --from=build /build/target/baitbox-0.1.0.jar app.jar
USER baitbox
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

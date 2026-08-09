# syntax=docker/dockerfile:1.7
FROM eclipse-temurin:21-jdk AS build

WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    ./gradlew \
    :applications:api-server:bootJar \
    :applications:scheduler-worker:bootJar \
    :applications:collector-worker:bootJar \
    :applications:processing-worker:bootJar \
    :applications:outbox-relay:bootJar \
    :applications:notification-worker:bootJar \
    :applications:search-worker:bootJar \
    :applications:analytics-worker:bootJar \
    --no-daemon

FROM eclipse-temurin:21-jre-jammy

ARG APP_MODULE
WORKDIR /app
COPY --from=build "/workspace/applications/${APP_MODULE}/build/libs/${APP_MODULE}-0.1.0-SNAPSHOT.jar" app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:InitialRAMPercentage=10", "-XX:MaxRAMPercentage=60", "-jar", "/app/app.jar"]

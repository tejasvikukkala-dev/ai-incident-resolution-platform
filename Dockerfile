# Release automation should override both references with approved immutable digests.
ARG BUILD_IMAGE=maven:3.9.9-eclipse-temurin-17
ARG RUNTIME_IMAGE=eclipse-temurin:17-jre-noble
FROM ${BUILD_IMAGE} AS build
WORKDIR /workspace
COPY pom.xml ./
COPY src ./src
RUN mvn -B -ntp -DskipTests package
FROM ${RUNTIME_IMAGE}
RUN groupadd --gid 65532 app && useradd --uid 65532 --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
COPY --from=build --chown=65532:65532 /workspace/target/incident-resolution-0.1.0-SNAPSHOT.jar /app/application.jar
USER 65532:65532
EXPOSE 8080
# Kubernetes probes use /actuator/health/liveness and /readiness; no shell/curl in runtime.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app/application.jar"]

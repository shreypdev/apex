FROM gradle:8.4-jdk17 AS builder

WORKDIR /app
COPY build.gradle.kts settings.gradle.kts ./
RUN gradle dependencies --no-daemon || true
COPY src ./src
RUN gradle bootJar --no-daemon

FROM eclipse-temurin:17-jre-jammy

WORKDIR /app
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*
COPY --from=builder /app/build/libs/*.jar app.jar
RUN useradd -m -u 1001 compliance && chown -R compliance:compliance /app
USER compliance

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"

HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
  CMD curl -f http://localhost:8094/actuator/health || exit 1

EXPOSE 8094
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]


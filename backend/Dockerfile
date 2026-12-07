# syntax=docker/dockerfile:1
# Image du backend monolithe (Spring Boot 3.2 / Java 21), construite en 2 etapes.

# ---------- Etape 1 : compilation ----------
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && cp target/*.jar /build/app.jar

# ---------- Etape 2 : execution ----------
FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/app.jar ./app.jar
RUN mkdir -p /app/uploads && chown -R app:app /app
USER app
EXPOSE 8081
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=12 \
  CMD nc -z 127.0.0.1 8081 || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

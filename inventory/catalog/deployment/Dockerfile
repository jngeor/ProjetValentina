# syntax=docker/dockerfile:1
# Build context: inventory/catalog
#   docker build -f deployment/Dockerfile -t valentina/catalog:local .

########## Build stage ##########
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY . .
# A Windows checkout (core.autocrlf=true) brings the wrapper with CRLF, which the Linux shell cannot run
RUN sed -i 's/\r$//' mvnw .mvn/wrapper/maven-wrapper.properties .mvn/maven.config \
    && sh mvnw -B -pl applications/app-service -am package -DskipTests \
    && cp applications/app-service/target/app-service-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

########## Runtime stage ##########
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S valentina && adduser -S valentina -G valentina

# Layers from the least to the most frequently changed, so a code change only rebuilds the last one
COPY --from=build --chown=valentina:valentina /workspace/extracted/dependencies/ ./
COPY --from=build --chown=valentina:valentina /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=valentina:valentina /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=valentina:valentina /workspace/extracted/application/ ./

USER valentina

VOLUME /tmp
EXPOSE 8080

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=70 -Djava.security.egd=file:/dev/./urandom"

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]

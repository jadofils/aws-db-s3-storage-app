# Onward delivery photo application: one image holding the Spring Boot API and the browser UI.
# Built by .github/workflows/build-and-push.yml and run on ECS Fargate (linux/amd64).

# ---- Build stage: compile and package the executable JAR ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Download dependencies first so they are cached while only the source changes.
COPY app/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY app/src ./src
# Tests already ran in the CI workflow; skip them here.
RUN mvn -q -B package -DskipTests

# ---- Runtime stage: JRE only, non-root ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S photos && adduser -S -G photos photos
COPY --from=build /build/target/onward-photos.jar /app/onward-photos.jar
USER photos
ENV PORT=8080
EXPOSE 8080
# The ALB checks GET /health. Database, bucket and heap settings come from the ECS task definition;
# credentials come from the ECS task role at runtime, never from this image.
ENTRYPOINT ["java", "-jar", "/app/onward-photos.jar"]

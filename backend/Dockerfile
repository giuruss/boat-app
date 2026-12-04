# Multi-stage build: the first stage compiles the application with the full JDK,
# the second runs it on a smaller image that contains only the Java runtime.

# --- Build stage ---
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Maven wrapper and pom.xml first: dependencies are downloaded again only when they change.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw --batch-mode dependency:go-offline

COPY src/ src/
# Tests are skipped here: the integration tests start PostgreSQL with Testcontainers,
# which needs a Docker daemon that is not available during an image build.
# They run in GitHub Actions and locally with ./mvnw verify.
RUN ./mvnw --batch-mode package -DskipTests \
    && cp target/boat-app-*.jar app.jar

# --- Runtime stage ---
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as an unprivileged user rather than root.
RUN groupadd --system boatapp && useradd --system --gid boatapp boatapp
USER boatapp

COPY --from=build /workspace/app.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

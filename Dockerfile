# Build stage: compile with the Maven wrapper. Tests run in CI (they need Docker for Testcontainers).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
RUN sh ./mvnw -B -q package -DskipTests

# Run stage: JRE only, non-root.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home labone
COPY --from=build /app/target/labone-backend-*.jar app.jar
USER labone
# Render sets PORT; application.yml reads it (8080 when unset).
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

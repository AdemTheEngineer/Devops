# Stage 1: build the jar with the full JDK
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Dependencies get their own layer, so a code change does not download them again
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
# Tests need Docker (Testcontainers), so they run in CI before this image is built
RUN sh ./mvnw -B -q -DskipTests package && mv target/*.jar app.jar

# Stage 2: small runtime image with only the JRE and the jar
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN addgroup -g 10001 app && adduser -D -H -u 10001 -G app app
COPY --from=build /app/app.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

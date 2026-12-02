# Build the executable JAR in an isolated Java 21 environment.
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./
# The Maven image sets MAVEN_CONFIG to its repository directory. Clear it when
# invoking this project's Maven Wrapper so it is not parsed as a Maven goal.
RUN chmod +x mvnw && MAVEN_CONFIG= ./mvnw dependency:go-offline

COPY src src
RUN MAVEN_CONFIG= ./mvnw -DskipTests package

# Run only the application artifact in a smaller Java 21 runtime image.
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --system spring && useradd --system --gid spring spring

COPY --from=build /workspace/target/*.jar app.jar

RUN mkdir -p /app/uploads/item && chown -R spring:spring /app

USER spring

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

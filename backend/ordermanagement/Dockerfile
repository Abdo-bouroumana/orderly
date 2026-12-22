FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app


COPY pom.xml lombok.config ./
RUN mvn -q dependency:go-offline

COPY src ./src
RUN mvn -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app

RUN useradd --system --no-create-home orderly
COPY --from=build /app/target/ordermanagement-0.0.1-SNAPSHOT.jar app.jar
USER orderly

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

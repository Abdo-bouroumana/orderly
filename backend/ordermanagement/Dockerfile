FROM maven:3.9-eclipse-temurin-21

WORKDIR /app

COPY . .

RUN mvn -q package -DskipTests

CMD ["java", "-jar", "target/ordermanagement-0.0.1-SNAPSHOT.jar"]

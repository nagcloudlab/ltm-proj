

# stage1 - using JDK 17 & Maven build .jar
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# stage2 - using JRE 17 runtime to run the built .jar
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app
COPY --from=build /app/target/greet-service-0.0.1-SNAPSHOT.jar /app.jar
EXPOSE 8080
CMD ["java", "-jar", "/app.jar"]



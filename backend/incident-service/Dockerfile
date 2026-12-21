# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && sed -i 's/\r$//' mvnw
COPY src src
RUN --mount=type=cache,id=sentinelops-maven,target=/root/.m2 ./mvnw -B -DskipTests package
FROM eclipse-temurin:25-jre
WORKDIR /service
COPY --from=build /src/target/incident-service-0.0.1-SNAPSHOT.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=Asia/Kolkata", "-jar", "app.jar"]

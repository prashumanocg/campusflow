FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/campusflow-1.0.0.jar app.jar
# Inside a container the app must accept connections from Docker, not only from itself.
ENV SERVER_ADDRESS=0.0.0.0
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

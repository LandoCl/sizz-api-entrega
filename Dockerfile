FROM eclipse-temurin:25-jdk AS development
WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -DskipTests dependency:go-offline

COPY src src
COPY docker docker

CMD ["sh", "docker/dev.sh"]

FROM development AS build
RUN ./mvnw -q -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar
USER 10001
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

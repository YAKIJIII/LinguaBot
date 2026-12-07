FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system linguabot && useradd --system --gid linguabot linguabot
COPY --from=build /app/target/backend-0.1.0.jar app.jar
USER linguabot
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]

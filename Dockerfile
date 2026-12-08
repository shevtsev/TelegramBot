FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B package dependency:copy-dependencies -DincludeScope=runtime

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/*.jar /app/bot.jar
COPY --from=build /app/target/dependency/ /app/lib/
USER 10001:10001
ENTRYPOINT ["java", "-cp", "/app/bot.jar:/app/lib/*", "com.example.Main"]

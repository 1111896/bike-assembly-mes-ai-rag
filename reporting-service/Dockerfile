FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /src/target/bike-assembly-reporting-*.jar /app/reporting.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/reporting.jar"]

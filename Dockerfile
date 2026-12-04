FROM maven:3.9.16-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY pom.xml ./pom.xml

RUN mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:go-offline

COPY src ./src
COPY tests ./tests

RUN mvn -B -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-noble

WORKDIR /app

COPY --from=build /workspace/target/yubi-challenge-bond-engine-1.0.0.jar /app/bond-engine.jar
COPY data ./data

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/bond-engine.jar"]

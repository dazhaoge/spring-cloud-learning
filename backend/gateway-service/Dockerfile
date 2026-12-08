FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY common ./common
COPY common-web ./common-web
COPY mybatis-support ./mybatis-support
COPY account-service ./account-service
COPY form-service ./form-service
COPY ai-service ./ai-service
COPY knowledge-service ./knowledge-service
COPY gateway-service ./gateway-service
RUN mvn -B -pl gateway-service -am package -DskipTests
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/gateway-service/target/gateway-service-0.2.0-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java","-jar","/app/app.jar"]

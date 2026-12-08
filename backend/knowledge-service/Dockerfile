FROM node:20-bookworm-slim AS weibo-cli
RUN npm install --global @weibo-ai/weibo-cli@0.9.10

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
# Keep Maven artifacts between image builds so code-only edits do not download the full reactor again.
RUN --mount=type=cache,id=spring-cloud-learning-maven,target=/root/.m2/repository \
    mvn -B -pl knowledge-service -am package -DskipTests
FROM eclipse-temurin:17-jre-jammy
COPY --from=weibo-cli /usr/local/bin/node /usr/local/bin/node
COPY --from=weibo-cli /usr/local/lib/node_modules/@weibo-ai/weibo-cli /usr/local/lib/node_modules/@weibo-ai/weibo-cli
WORKDIR /app
COPY --from=build /workspace/knowledge-service/target/knowledge-service-0.2.0-SNAPSHOT.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java","-jar","/app/app.jar"]

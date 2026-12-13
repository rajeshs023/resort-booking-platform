# syntax=docker/dockerfile:1
# One Dockerfile for every service: docker build --build-arg MODULE=auth-service .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY . .
ARG MODULE=inventory-service
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -pl ${MODULE} -am -DskipTests package

FROM eclipse-temurin:17-jre
ARG MODULE=inventory-service
WORKDIR /app
COPY --from=build /workspace/${MODULE}/target/*.jar app.jar
ENV MODULE=${MODULE}
COPY docker/entrypoint.sh /app/entrypoint.sh
RUN sed -i 's/\r$//' /app/entrypoint.sh
ENTRYPOINT ["bash", "/app/entrypoint.sh"]

# Packages this whole repo, then runs EmployeeSyncJob specifically as the
# container's entrypoint - this is what gets built and pushed, then handed
# to Cloud Run as "the container to run as a job." See README.md for the
# gcloud commands that take this image and turn it into an actual Cloud
# Run Job resource.
#
# Multi-stage build, non-root user, specific base image tags - per this
# repo's infra.md rules.

FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/gcp-learning-lab-0.0.1-SNAPSHOT.jar app.jar
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser
ENTRYPOINT ["java", "-cp", "app.jar", "com.ashfaq.gcplab._17_cloudrun.EmployeeSyncJob"]

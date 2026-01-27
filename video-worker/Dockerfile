# Build stage
FROM gradle:8.14-jdk21 AS build
WORKDIR /app

# Copy gradle files first for caching
COPY build.gradle settings.gradle ./
COPY gradle ./gradle
COPY gradlew gradlew.bat ./

# Copy source code
COPY video-api ./video-api
COPY video-worker ./video-worker

# Build the application
RUN gradle :video-worker:bootJar -x test --no-daemon

# Run stage - using full JRE with FFmpeg
FROM eclipse-temurin:21-jre

# Install FFmpeg
RUN apt-get update && \
    apt-get install -y ffmpeg && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /app/video-worker/build/libs/*-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]

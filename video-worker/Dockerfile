# Build stage
FROM gradle:8.14-jdk21 AS build
WORKDIR /app

# Copy gradle files first for dependency caching
COPY build.gradle settings.gradle ./
COPY gradle ./gradle
COPY gradlew gradlew.bat ./

# Copy only build.gradle files to cache dependencies
COPY video-api/build.gradle ./video-api/build.gradle
COPY video-worker/build.gradle ./video-worker/build.gradle

# Download dependencies (cached with BuildKit)
RUN --mount=type=cache,target=/home/gradle/.gradle/caches,id=gradle-worker \
    gradle dependencies --no-daemon || true

# Copy source code
COPY video-api/src ./video-api/src
COPY video-worker/src ./video-worker/src

# Build the application (using cached dependencies)
RUN --mount=type=cache,target=/home/gradle/.gradle/caches,id=gradle-worker \
    gradle :video-worker:bootJar -x test --no-daemon

# Run stage - using full JRE with FFmpeg
FROM eclipse-temurin:21-jre

# Install FFmpeg
RUN apt-get update && \
    apt-get install -y ffmpeg && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /app/video-worker/build/libs/app.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]

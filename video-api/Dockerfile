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
RUN --mount=type=cache,target=/home/gradle/.gradle/caches,id=gradle-api \
    gradle dependencies --no-daemon || true

# Copy source code
COPY video-api/src ./video-api/src
COPY video-worker/src ./video-worker/src

# Build the application (using cached dependencies)
RUN --mount=type=cache,target=/home/gradle/.gradle/caches,id=gradle-api \
    gradle :video-api:bootJar -x test --no-daemon

# Run stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/video-api/build/libs/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

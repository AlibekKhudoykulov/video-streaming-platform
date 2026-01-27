FROM eclipse-temurin:21-jre

RUN apt-get update && apt-get install -y ffmpeg

WORKDIR /app
COPY target/video-worker.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]

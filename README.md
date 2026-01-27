# Video Streaming Platform

A scalable backend system for uploading, processing, and streaming videos.

## Architecture
- Upload API (Spring Boot)
- Async video processing with Kafka
- FFmpeg-based HLS conversion
- MinIO (S3-compatible storage)

## Tech Stack
- Java 21
- Spring Boot
- Kafka
- MinIO
- FFmpeg
- Docker & Docker Compose

## Services
- video-api: handles upload & metadata
- video-worker: processes videos asynchronously

## How to run locally
```bash
docker-compose up
./gradlew bootRun

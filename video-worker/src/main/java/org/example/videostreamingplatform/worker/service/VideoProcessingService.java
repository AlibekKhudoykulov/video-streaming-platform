package org.example.videostreamingplatform.worker.service;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.videostreamingplatform.worker.entity.Video;
import org.example.videostreamingplatform.worker.entity.VideoStatus;
import org.example.videostreamingplatform.worker.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Service
@RequiredArgsConstructor
@Slf4j
public class VideoProcessingService {

    private final MinioClient minioClient;
    private final VideoRepository videoRepository;

    @Value("${minio.bucket.raw}")
    private String rawBucket;

    @Value("${minio.bucket.processed}")
    private String processedBucket;

    @Value("${ffmpeg.path:ffmpeg}")
    private String ffmpegPath;

    public void process(Long videoId) throws Exception {
        log.info("Starting to process video: {}", videoId);

        Video video = videoRepository.findById(videoId).orElseThrow();
        video.setStatus(VideoStatus.PROCESSING);
        videoRepository.save(video);

        Path workDir = Files.createTempDirectory("video-" + videoId);
        Path inputFile = workDir.resolve("input.mp4");

        try {
            // Download from MinIO
            log.info("Downloading video from MinIO bucket: {}, key: {}", rawBucket, video.getStorageKey());
            try (InputStream stream = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(rawBucket)
                            .object(video.getStorageKey())
                            .build())) {
                Files.copy(stream, inputFile, StandardCopyOption.REPLACE_EXISTING);
            }
            log.info("Downloaded video to: {}", inputFile);

            // FFmpeg HLS transcoding
            Path hlsDir = workDir.resolve("hls");
            Files.createDirectories(hlsDir);

            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath, "-i", inputFile.toString(),
                    "-codec:", "copy",
                    "-start_number", "0",
                    "-hls_time", "6",
                    "-hls_list_size", "0",
                    "-f", "hls",
                    hlsDir.resolve("index.m3u8").toString()
            );
            pb.redirectErrorStream(true);
            pb.inheritIO();

            log.info("Starting FFmpeg process...");
            Process process = pb.start();
            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new RuntimeException("FFmpeg failed with exit code: " + exitCode);
            }
            log.info("FFmpeg completed successfully");

            // Upload processed files to MinIO
            try (var files = Files.list(hlsDir)) {
                files.forEach(file -> {
                    try (InputStream is = Files.newInputStream(file)) {
                        String objectName = "videos/" + videoId + "/" + file.getFileName();
                        log.info("Uploading {} to bucket {}", objectName, processedBucket);
                        minioClient.putObject(
                                PutObjectArgs.builder()
                                        .bucket(processedBucket)
                                        .object(objectName)
                                        .stream(is, Files.size(file), -1)
                                        .build()
                        );
                    } catch (Exception e) {
                        log.error("Failed to upload file: {}", file, e);
                        throw new RuntimeException(e);
                    }
                });
            }

            video.setStatus(VideoStatus.READY);
            videoRepository.save(video);
            log.info("Video {} processed successfully", videoId);

        } catch (Exception e) {
            log.error("Failed to process video {}: {}", videoId, e.getMessage(), e);
            video.setStatus(VideoStatus.FAILED);
            videoRepository.save(video);
            throw e;
        } finally {
            // Cleanup temp files
            try {
                Files.walk(workDir)
                        .sorted((a, b) -> -a.compareTo(b))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (Exception ignored) {}
                        });
            } catch (Exception ignored) {}
        }
    }
}


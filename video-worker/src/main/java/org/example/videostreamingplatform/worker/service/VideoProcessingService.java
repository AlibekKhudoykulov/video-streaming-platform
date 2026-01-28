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

            // Extract duration using FFprobe
            Long durationSeconds = extractDuration(inputFile);
            log.info("Video duration: {} seconds", durationSeconds);
            video.setDurationSeconds(durationSeconds);
            videoRepository.save(video);

            // FFmpeg HLS transcoding
            Path hlsDir = workDir.resolve("hls");
            Files.createDirectories(hlsDir);

            // Create resolution directories
            Files.createDirectories(hlsDir.resolve("360p"));
            Files.createDirectories(hlsDir.resolve("480p"));
            Files.createDirectories(hlsDir.resolve("720p"));
            Files.createDirectories(hlsDir.resolve("1080p"));

            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-i", inputFile.toString(),
                    "-filter_complex",
                    "[0:v]split=4[v1][v2][v3][v4];" +
                            "[v1]scale=640:360[v1out];" +
                            "[v2]scale=854:480[v2out];" +
                            "[v3]scale=1280:720[v3out];" +
                            "[v4]scale=1920:1080[v4out]",
                    "-map", "[v1out]", "-map", "0:a?", "-b:v:0", "800k",
                    "-map", "[v2out]", "-map", "0:a?", "-b:v:1", "1400k",
                    "-map", "[v3out]", "-map", "0:a?", "-b:v:2", "2800k",
                    "-map", "[v4out]", "-map", "0:a?", "-b:v:3", "5000k",
                    "-f", "hls",
                    "-hls_time", "6",
                    "-hls_playlist_type", "vod",
                    "-hls_segment_filename", hlsDir + "/%v/segment_%03d.ts",
                    "-master_pl_name", "master.m3u8",
                    "-var_stream_map", "v:0,name:360p v:1,name:480p v:2,name:720p v:3,name:1080p",
                    hlsDir + "/%v/index.m3u8"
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
            try (var hlsFiles = Files.walk(hlsDir)) {
                hlsFiles.filter(Files::isRegularFile)
                        .forEach(file -> {
                            String objectName = "videos/" + videoId + "/" + hlsDir.relativize(file);
                            try (InputStream is = Files.newInputStream(file)) {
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
            try (var walkStream = Files.walk(workDir)) {
                walkStream.sorted((a, b) -> -a.compareTo(b))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (Exception ignored) {}
                        });
            } catch (Exception ignored) {}
        }
    }

    private Long extractDuration(Path inputFile) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "ffprobe",
                    "-v", "error",
                    "-show_entries", "format=duration",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    inputFile.toString()
            );
            pb.redirectErrorStream(true);

            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes()).trim();
            int exitCode = process.waitFor();

            if (exitCode == 0 && !output.isEmpty()) {
                double duration = Double.parseDouble(output);
                return Math.round(duration);
            }
        } catch (Exception e) {
            log.warn("Failed to extract duration: {}", e.getMessage());
        }
        return 0L;
    }
}


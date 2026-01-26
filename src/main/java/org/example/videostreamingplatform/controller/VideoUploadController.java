package org.example.videostreamingplatform.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.videostreamingplatform.model.Video;
import org.example.videostreamingplatform.model.VideoStatus;
import org.example.videostreamingplatform.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
public class VideoUploadController {

    private final S3Client s3Client;
    private final VideoRepository videoRepository;

    @Value("${minio.bucket.raw}")
    private String rawBucket;

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam MultipartFile file)
            throws IOException {

        Video video = new Video();
        video.setOriginalFileName(file.getOriginalFilename());
        video.setStatus(VideoStatus.UPLOADED);
        video.setCreatedAt(Instant.now());

        video = videoRepository.save(video);

        String key = video.getId() + "/original.mp4";

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(rawBucket)
                        .key(key)
                        .contentType(file.getContentType())
                        .build(),
                RequestBody.fromBytes(file.getBytes())
        );

        video.setStorageKey(key);
        videoRepository.save(video);

        // TODO: publish VideoUploadedEvent

        return ResponseEntity.ok(Map.of(
                "videoId", video.getId(),
                "status", video.getStatus()
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getStatus(@PathVariable Long id) {

        Video video = videoRepository.findById(id)
                .orElseThrow();

        return ResponseEntity.ok(Map.of(
                "id", video.getId(),
                "status", video.getStatus()
        ));
    }

}

package org.example.videostreamingplatform.service;

import lombok.RequiredArgsConstructor;
import org.example.videostreamingplatform.model.Video;
import org.example.videostreamingplatform.model.VideoStatus;
import org.example.videostreamingplatform.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class VideoService {

    private final VideoRepository videoRepository;
    private final VideoEventProducer producer;
    private final S3Client s3Client;

    @Value("${minio.bucket.raw}")
    private String rawBucket;

    public ResponseEntity<Map<String, ? extends Serializable>> upload(MultipartFile file) throws IOException {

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

        producer.sendVideoUploadedEvent(video);

        return ResponseEntity.ok(Map.of(
                "videoId", video.getId(),
                "status", video.getStatus()
        ));
    }

    public ResponseEntity<Map<String, ? extends Serializable>> getStatus(Long id) {
        Video video = videoRepository.findById(id)
                .orElseThrow();

        return ResponseEntity.ok(Map.of(
                "id", video.getId(),
                "status", video.getStatus()
        ));
    }
}

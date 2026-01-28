package org.example.videostreamingplatform.controller;

import lombok.RequiredArgsConstructor;
import org.example.videostreamingplatform.model.Video;
import org.example.videostreamingplatform.model.VideoStatus;
import org.example.videostreamingplatform.model.responseDto.VideoStreamResponse;
import org.example.videostreamingplatform.repository.VideoRepository;
import org.example.videostreamingplatform.service.VideoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
public class VideoUploadController {

    private final VideoService service;
    private final VideoRepository videoRepository;

    @Value("${cdn.base-url}")
    private String cdnBaseUrl;

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) throws IOException {
        return service.upload(file);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getStatus(@PathVariable Long id) {
        return service.getStatus(id);
    }

    @GetMapping("/{id}/stream")
    public VideoStreamResponse stream(@PathVariable Long id) {

        Video video = videoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (video.getStatus() != VideoStatus.READY) {
            return new VideoStreamResponse(
                    video.getId(),
                    video.getStatus().name(),
                    null,
                    List.of(),
                    0
            );
        }

        String masterUrl =
                cdnBaseUrl + "/videos/" + video.getId() + "/master.m3u8";

        return new VideoStreamResponse(
                video.getId(),
                video.getStatus().name(),
                masterUrl,
                List.of("360p", "480p", "720p", "1080p"),
                video.getDurationSeconds() != null ? video.getDurationSeconds() : 0
        );
    }
}

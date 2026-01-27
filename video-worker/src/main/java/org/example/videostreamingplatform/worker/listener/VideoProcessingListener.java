package org.example.videostreamingplatform.worker.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.videostreamingplatform.worker.service.VideoProcessingService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class VideoProcessingListener {

    private final VideoProcessingService service;

    @KafkaListener(topics = "video-uploaded", groupId = "video-workers")
    public void listen(String videoIdStr) {
        Long videoId = Long.valueOf(videoIdStr);
        try {
            service.process(videoId);
        } catch (Exception e) {
            log.error("Failed to process video {}: {}", videoId, e.getMessage(), e);
        }
    }
}


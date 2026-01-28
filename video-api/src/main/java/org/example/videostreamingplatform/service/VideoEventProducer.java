package org.example.videostreamingplatform.service;

import lombok.RequiredArgsConstructor;
import org.example.videostreamingplatform.model.Video;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VideoEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public void sendVideoUploadedEvent(Video video) {
        kafkaTemplate.send("video-uploaded", video.getId().toString(), video.getId().toString());
    }
}


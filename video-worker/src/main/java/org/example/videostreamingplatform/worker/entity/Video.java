package org.example.videostreamingplatform.worker.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "videos")
@Getter
@Setter
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String originalFileName;

    private String storageKey;

    @Enumerated(EnumType.STRING)
    private VideoStatus status;

    private Instant createdAt;

    private Long durationSeconds;
}

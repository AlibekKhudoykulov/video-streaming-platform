package org.example.videostreamingplatform.worker.repository;

import org.example.videostreamingplatform.worker.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoRepository
        extends JpaRepository<Video, Long> {
}

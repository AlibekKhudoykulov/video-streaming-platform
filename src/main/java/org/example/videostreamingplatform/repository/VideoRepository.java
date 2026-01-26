package org.example.videostreamingplatform.repository;

import org.example.videostreamingplatform.model.Video;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoRepository
        extends JpaRepository<Video, Long> {
}

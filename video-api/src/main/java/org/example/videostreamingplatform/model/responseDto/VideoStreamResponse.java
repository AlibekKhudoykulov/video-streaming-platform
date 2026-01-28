package org.example.videostreamingplatform.model.responseDto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class VideoStreamResponse {
    private Long videoId;
    private String status;
    private String masterPlaylistUrl;
    private List<String> resolutions;
    private long durationSeconds;
}


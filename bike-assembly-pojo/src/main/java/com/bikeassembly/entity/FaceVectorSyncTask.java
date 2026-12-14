package com.bikeassembly.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FaceVectorSyncTask {
    private Long userId;
    private String templateVersion;
    private String operation;
    private int attempts;
    private LocalDateTime nextAttemptAt;
}

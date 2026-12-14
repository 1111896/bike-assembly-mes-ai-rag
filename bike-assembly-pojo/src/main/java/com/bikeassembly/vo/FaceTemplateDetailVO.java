package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Builder
public class FaceTemplateDetailVO {
    private boolean registered;
    private boolean usable;
    private String indexStatus;
    private String cleanupStatus;
    private String enrollmentSource;
    private LocalDateTime updatedAt;
    private LocalDateTime consentedAt;
}

package com.bikeassembly.vo;

import lombok.Data;
import java.time.LocalDateTime;

/** Sanitized activity. No images, vectors, scores, credentials or infrastructure details. */
@Data
public class FaceEventVO {
    private String action;
    private String result;
    private String operator;
    private LocalDateTime occurredAt;
}

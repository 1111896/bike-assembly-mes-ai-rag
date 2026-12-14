package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Value;

/** Safe for login pages; infrastructure diagnostics remain admin-only. */
@Value
@Builder
public class FaceEnrollmentReadinessVO {
    boolean ready;
    boolean enrollmentReady;
    boolean demoMode;
    String reason;
}

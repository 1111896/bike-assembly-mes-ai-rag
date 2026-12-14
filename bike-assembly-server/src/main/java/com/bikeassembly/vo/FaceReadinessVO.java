package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FaceReadinessVO {
    private boolean ready;
    private boolean enrollmentReady;
    private boolean vectorStoreReady;
    private boolean encryptionKeyConfigured;
    private boolean faceServiceReachable;
    private boolean weightsLoaded;
    private boolean thresholdCalibrated;
    private boolean demoMode;
    private double effectiveThreshold;
    private String calibrationStatus;
    private String reason;
}

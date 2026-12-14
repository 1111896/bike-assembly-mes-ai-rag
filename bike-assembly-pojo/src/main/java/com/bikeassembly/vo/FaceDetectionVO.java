package com.bikeassembly.vo;

import java.util.List;

/** No identity or biometric features can be serialized by this public response. */
public record FaceDetectionVO(int faceCount, List<Box> boxes, boolean quality, String code, String message) {
    public record Box(double x, double y, double width, double height) { }
}

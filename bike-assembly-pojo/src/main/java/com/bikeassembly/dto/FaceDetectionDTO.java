package com.bikeassembly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FaceDetectionDTO {
    @NotBlank
    @Size(max = 5_600_000, message = "人脸图像过大")
    private String imageBase64;
}

package com.bikeassembly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.util.List;

@Data
public class FaceTemplateDTO implements Serializable {
    @Size(max = 5_600_000, message = "人脸图像过大")
    private String imageBase64;

    @Size(min = 1, max = 3, message = "请上传 1 到 3 张人脸图片")
    private List<@NotBlank @Size(max = 5_600_000) String> images;

    @Size(min = 3, max = 3, message = "摄像头录入需要 3 帧连续画面")
    private List<@NotBlank @Size(max = 5_600_000) String> frames;

    @AssertTrue(message = "请先阅读并同意人脸模板处理说明")
    private Boolean consent;
}

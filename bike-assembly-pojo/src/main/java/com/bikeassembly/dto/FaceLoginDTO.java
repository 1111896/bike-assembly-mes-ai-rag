package com.bikeassembly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

import java.io.Serializable;

/**
 * 人脸登录请求。采集帧只在本次请求内存中处理，不落盘。
 */
@Data
public class FaceLoginDTO implements Serializable {
    @Size(max = 80, message = "账号长度不能超过 80 个字符")
    private String username;

    @NotBlank(message = "识别会话标识不能为空")
    private String challengeId;

    @NotEmpty(message = "请对准摄像头完成采集")
    @Size(min = 3, max = 3, message = "快速识别需要 3 帧连续画面")
    private List<@NotBlank @Size(max = 5_600_000) String> frames;
}

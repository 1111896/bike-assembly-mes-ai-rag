package com.bikeassembly.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MesReportArchiveVO {
    private Long archiveId;
    private String reportType;
    private String fileName;
    private String dataScope;
    private Long fileSize;
    private String sha256;
    private LocalDateTime createTime;
    private LocalDateTime expiresAt;
}

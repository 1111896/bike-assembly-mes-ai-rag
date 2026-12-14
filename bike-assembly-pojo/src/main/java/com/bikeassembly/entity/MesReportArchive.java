package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("mes_report_archive")
public class MesReportArchive {
    @TableId(value="archive_id", type=IdType.AUTO) private Long archiveId;
    private Long ownerUserId;
    private String reportType;
    private String fileName;
    private String objectKey;
    private String filterJson;
    private String dataScope;
    private Long fileSize;
    private String sha256;
    private LocalDateTime expiresAt;
    private LocalDateTime createTime;
}

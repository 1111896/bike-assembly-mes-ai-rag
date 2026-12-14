package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_outbox_event")
public class SysOutboxEvent {
    @TableId(type = IdType.INPUT)
    private String eventId;
    private String eventType;
    private String routingKey;
    private String payload;
    private String status;
    private Integer attempts;
    private LocalDateTime nextRetryAt;
    private LocalDateTime createTime;
    private LocalDateTime publishedAt;
    private String lastError;
}

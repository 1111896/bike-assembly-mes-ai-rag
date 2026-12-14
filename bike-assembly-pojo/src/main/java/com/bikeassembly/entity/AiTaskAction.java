package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("ai_task_action")
public class AiTaskAction {
    @TableId(type = IdType.INPUT)
    private String actionId;
    private String taskId;
    private Long ownerId;
    private String operation;
    private Long workOrderId;
    private String target;
    private String impact;
    private String reason;
    private Integer expectedVersion;
    private String expectedStatus;
    private String status;
    private String resultJson;
    private LocalDateTime createdAt;
    private LocalDateTime confirmedAt;
}

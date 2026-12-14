package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("ai_workspace")
public class AiWorkspace {
    @TableId(type = IdType.AUTO)
    private Long workspaceId;
    private Long ownerId;
    private String name;
    private String context;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

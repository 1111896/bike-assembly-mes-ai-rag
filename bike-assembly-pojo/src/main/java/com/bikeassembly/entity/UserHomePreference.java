package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("user_home_preference")
public class UserHomePreference implements Serializable {
    @TableId("user_id")
    private Long userId;
    private String shortcutKeys;
    private LocalDateTime updatedAt;
}

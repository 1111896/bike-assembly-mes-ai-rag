package com.bikeassembly.dto.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备维修消息 DTO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentMessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 设备ID */
    private Long equipmentId;
    /** 设备编码 */
    private String equipmentCode;
    /** 事件类型：FAULT / REPAIR / MAINTAIN */
    private String eventType;
    /** 事件时间 */
    private LocalDateTime createTime;
}

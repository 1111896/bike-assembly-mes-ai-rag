package com.bikeassembly.dto;

import lombok.Data;
import java.time.LocalDateTime;

import java.io.Serializable;

@Data
public class BaseEquipmentDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 设备ID */
    private Long equipmentId;
    /** 设备编码 */
    private String equipmentCode;
    /** 设备名称 */
    private String equipmentName;
    /** 所属生产单元 */
    private Long unitId;
    /** 规格型号 */
    private String model;
    /** 设备状态 */
    private String status;
    /** 创建时间 */
    private LocalDateTime createTime;
}

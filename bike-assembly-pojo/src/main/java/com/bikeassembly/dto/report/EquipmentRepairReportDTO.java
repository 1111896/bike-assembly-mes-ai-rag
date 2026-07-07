package com.bikeassembly.dto.report;

import lombok.Data;

import java.io.Serializable;

@Data
public class EquipmentRepairReportDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String startTime;
    private String endTime;
    private Long equipmentId;
    private String status;
}

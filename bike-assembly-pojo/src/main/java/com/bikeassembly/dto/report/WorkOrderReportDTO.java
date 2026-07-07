package com.bikeassembly.dto.report;

import lombok.Data;

import java.io.Serializable;

@Data
public class WorkOrderReportDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String startTime;
    private String endTime;
    private String status;
    private Long itemId;
}

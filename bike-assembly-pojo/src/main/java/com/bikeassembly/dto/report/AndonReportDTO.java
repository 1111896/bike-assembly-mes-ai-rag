package com.bikeassembly.dto.report;

import lombok.Data;

import java.io.Serializable;

@Data
public class AndonReportDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String startTime;
    private String endTime;
    private String alertType;
    private String level;
    private String status;
}

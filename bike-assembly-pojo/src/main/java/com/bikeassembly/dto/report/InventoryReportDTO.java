package com.bikeassembly.dto.report;

import lombok.Data;

import java.io.Serializable;

@Data
public class InventoryReportDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long itemId;
    private Long locationId;
    private String itemType;
}

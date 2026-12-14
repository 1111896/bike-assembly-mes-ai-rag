package com.bikeassembly.rmi;

import java.io.Serializable;
import java.math.BigDecimal;

public record WorkOrderSummary(Long workOrderId, String workOrderNo, String productName,
                               String status, BigDecimal planQuantity,
                               long completedProcesses, long totalProcesses) implements Serializable {
    private static final long serialVersionUID = 1L;
}

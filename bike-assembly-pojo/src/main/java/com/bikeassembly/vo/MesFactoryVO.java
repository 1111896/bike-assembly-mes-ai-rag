package com.bikeassembly.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class MesFactoryVO {
    private Long factoryId;
    private String factoryCode;
    private String factoryName;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Long workUnitId;
    private String workUnitName;
    private boolean locationConfigured;
    private long activeWorkOrders;
    private long todayCompletedWorkOrders;
    private long openAlerts;
    private long availableEquipment;
    private long faultEquipment;
    private BigDecimal firstPassRate;
}

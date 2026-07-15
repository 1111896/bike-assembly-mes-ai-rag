package com.bikeassembly.enums;

import lombok.Getter;

/**
 * 生产工单状态枚举。
 * CHAR(1) 编码，向后兼容现有数据。
 */
@Getter
public enum WorkOrderStatus {

    CREATED("0", "已创建"),
    IN_PROGRESS("1", "生产中"),
    COMPLETED("2", "已完工"),
    CLOSED("3", "已关闭"),
    RELEASED("4", "已下达"),
    PAUSED("5", "已暂停"),
    CANCELLED("6", "已取消");

    private final String code;
    private final String label;

    WorkOrderStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static WorkOrderStatus fromCode(String code) {
        for (WorkOrderStatus s : values()) {
            if (s.code.equals(code)) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知工单状态码: " + code);
    }

    /**
     * 是否为终端状态 — 不可再做任何流转。
     */
    public boolean isTerminal() {
        return this == CLOSED || this == CANCELLED;
    }

    /**
     * 是否允许生产操作（报工、开工等）。
     */
    public boolean isProductionActive() {
        return this == RELEASED || this == IN_PROGRESS;
    }
}

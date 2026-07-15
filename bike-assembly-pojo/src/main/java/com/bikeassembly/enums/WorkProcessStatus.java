package com.bikeassembly.enums;

import lombok.Getter;

/**
 * 工序流转状态枚举。
 * CHAR(1) 编码，向后兼容现有数据。
 */
@Getter
public enum WorkProcessStatus {

    PENDING("0", "待开始"),
    IN_PROGRESS("1", "进行中"),
    COMPLETED("2", "已完成"),
    WAIT_INSPECTION("3", "待检"),
    QUALIFIED("4", "检验合格"),
    REJECTED("5", "检验不合格"),
    REWORK("6", "返工中"),
    SKIPPED("7", "已跳过"),
    CANCELLED("8", "已取消"),
    READY("9", "可开工");

    private final String code;
    private final String label;

    WorkProcessStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static WorkProcessStatus fromCode(String code) {
        for (WorkProcessStatus s : values()) {
            if (s.code.equals(code)) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知工序状态码: " + code);
    }

    /**
     * 是否为终端状态 — 不可再做任何流转。
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == SKIPPED || this == CANCELLED;
    }

    /**
     * 是否可开始工作（手动开工）。
     */
    public boolean isStartable() {
        return this == READY;
    }
}

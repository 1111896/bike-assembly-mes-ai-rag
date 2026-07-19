package com.bikeassembly.vo;

import lombok.Data;
import java.time.LocalDateTime;

import java.io.Serializable;

@Data
public class QmsInspectionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 质检单ID */
    private Long inspectionId;
    /** 质检单号 */
    private String inspectionNo;
    /** 工单ID */
    private Long workOrderId;
    /** 工序ID（基础工序） */
    private Long processId;
    /** 工序执行记录ID */
    private Long processRecordId;
    /** 检验结果 */
    private String result;
    /** 质检明细JSON */
    private String detailsJson;
    /** 检验人 */
    private String inspector;
    /** 检验人ID */
    private Long inspectorUserId;
    /** 检验时间 */
    private LocalDateTime inspectionTime;
    /** 状态 */
    private String status;
}

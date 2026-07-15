package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import java.io.Serializable;

@Data
@TableName("pro_work_order")
public class ProWorkOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 工单ID */
    @TableId(value = "work_order_id", type = IdType.AUTO)
    private Long workOrderId;
    /** 工单编号 */
    @TableField("work_order_no")
    private String workOrderNo;
    /** 订单号 */
    @TableField("order_no")
    private String orderNo;
    /** 产品ID */
    @TableField("item_id")
    private Long itemId;
    /** 计划数量 */
    @TableField("plan_qty")
    private BigDecimal planQty;
    /** 单位 */
    @TableField("unit")
    private String unit;
    /** 计划开始时间 */
    @TableField("plan_start_time")
    private LocalDateTime planStartTime;
    /** 计划结束时间 */
    @TableField("plan_end_time")
    private LocalDateTime planEndTime;
    /** 派工单元 */
    @TableField("work_unit_id")
    private Long workUnitId;
    /** 工艺路线ID */
    @TableField("route_id")
    private Long routeId;
    /** 指派执行人ID */
    @TableField("assignee_user_id")
    private Long assigneeUserId;
    /** 工单状态 */
    @TableField("status")
    private String status;
    /** 乐观锁版本号 */
    @TableField("version")
    @com.baomidou.mybatisplus.annotation.Version
    private Integer version;
    /** 实际开始时间 */
    @TableField("actual_start_time")
    private LocalDateTime actualStartTime;
    /** 实际完工时间 */
    @TableField("actual_end_time")
    private LocalDateTime actualEndTime;
    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
}

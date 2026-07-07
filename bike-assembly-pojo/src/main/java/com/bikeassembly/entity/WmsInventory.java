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
@TableName("wms_inventory")
public class WmsInventory implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 库存ID */
    @TableId(value = "inventory_id", type = IdType.AUTO)
    private Long inventoryId;
    /** 物料ID */
    @TableField("item_id")
    private Long itemId;
    /** 库位ID */
    @TableField("location_id")
    private Long locationId;
    /** 库存数量 */
    @TableField("qty")
    private BigDecimal qty;
    /** 锁定数量 */
    @TableField("locked_qty")
    private BigDecimal lockedQty;
    /** 批次号 */
    @TableField("batch_no")
    private String batchNo;
    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}

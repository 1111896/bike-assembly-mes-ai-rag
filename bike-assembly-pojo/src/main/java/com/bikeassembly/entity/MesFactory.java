package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mes_factory")
public class MesFactory {
    @TableId(value = "factory_id", type = IdType.AUTO)
    private Long factoryId;
    private String factoryCode;
    private String factoryName;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

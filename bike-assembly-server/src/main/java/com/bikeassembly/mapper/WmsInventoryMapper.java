package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.WmsInventory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WmsInventoryMapper extends BaseMapper<WmsInventory> {

    List<WmsInventory> selectListByCondition(@Param("itemCode") String itemCode,
                                              @Param("itemName") String itemName,
                                              @Param("warehouseName") String warehouseName);

    /**
     * 跨表检查库存被外键引用的次数。
     * 当前暂无表直接以外键引用 wms_inventory.inventory_id，
     * 保留此方法便于未来扩展。
     */
    int countReferences(@Param("inventoryId") Long inventoryId);
}

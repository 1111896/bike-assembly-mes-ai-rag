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
}

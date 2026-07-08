package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.BaseEquipment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BaseEquipmentMapper extends BaseMapper<BaseEquipment> {

    int countReferences(@Param("equipmentId") Long equipmentId);
}

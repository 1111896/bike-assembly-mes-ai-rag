package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.QmsInspection;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface QmsInspectionMapper extends BaseMapper<QmsInspection> {

    int countReferences(@Param("inspectionId") Long inspectionId);

    List<QmsInspection> selectListByCondition(@Param("inspectionNo") String inspectionNo,
                                               @Param("itemName") String itemName,
                                               @Param("inspector") String inspector);
}

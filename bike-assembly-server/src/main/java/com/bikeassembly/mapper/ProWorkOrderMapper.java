package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.entity.ProWorkOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProWorkOrderMapper extends BaseMapper<ProWorkOrder> {

    int countReferences(@Param("workOrderId") Long workOrderId);

    List<ProWorkOrder> selectListByCondition(@Param("orderNo") String orderNo,
                                              @Param("productName") String productName);

    IPage<ProWorkOrder> selectPageByCondition(Page<ProWorkOrder> page,
                                               @Param("orderNo") String orderNo,
                                               @Param("productName") String productName,
                                               @Param("assigneeUserId") Long assigneeUserId);
}

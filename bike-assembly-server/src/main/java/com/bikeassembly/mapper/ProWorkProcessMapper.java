package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.entity.ProWorkProcess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

@Mapper
public interface ProWorkProcessMapper extends BaseMapper<ProWorkProcess> {

    /**
     * 分页查询工序记录。
     * scope=mine 时传入 assigneeUserId（JOIN 工单表匹配指派人和操作人），
     * 旧版兼容仍支持只传 operatorUserId。
     */
    IPage<ProWorkProcess> selectPageByCondition(Page<ProWorkProcess> page,
                                                 @Param("operatorUserId") Long operatorUserId,
                                                 @Param("assigneeUserId") Long assigneeUserId);

    /**
     * 原子累加报工数量，带计划数量上限校验。
     * 受影响行数为 0 时表示：版本冲突 / 超量报工 / 记录不存在。
     */
    int accumulateReportQty(@Param("processRecordId") Long processRecordId,
                            @Param("version") Integer version,
                            @Param("reportQty") BigDecimal reportQty);

    /**
     * 获取工单下最大工序顺序号。
     */
    int selectMaxStepSeqByWorkOrderId(@Param("workOrderId") Long workOrderId);
}

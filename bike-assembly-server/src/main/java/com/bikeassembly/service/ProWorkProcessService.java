package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.ProWorkProcessVO;

public interface ProWorkProcessService extends IService<ProWorkProcess> {

    ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto);

    ProWorkProcessVO updateProWorkProcess(Long id, ProWorkProcessDTO dto);

    ProWorkProcessVO getProWorkProcessById(Long id);

    PageResult<ProWorkProcessVO> listProWorkProcesses(Long page, Long size, String scope);

    void deleteProWorkProcess(Long id);

    /** 开始工序：READY → IN_PROGRESS */
    ProWorkProcessVO startProWorkProcess(Long id);

    /** 完成工序（旧接口保留兼容）：进行中 → 已完成 */
    ProWorkProcessVO completeProWorkProcess(Long id);

    /** 报工并送检：IN_PROGRESS → WAIT_INSPECTION */
    ProWorkProcessVO reportWithInspection(Long id, java.math.BigDecimal reportQty, String qcResultNote);

    /** 报工完成（无需质检）：IN_PROGRESS → COMPLETED */
    ProWorkProcessVO reportComplete(Long id, java.math.BigDecimal reportQty);

    /** 质检通过：WAIT_INSPECTION → QUALIFIED，然后自动 → COMPLETED */
    ProWorkProcessVO qcPass(Long id, String qcNote);

    /** 质检不合格：WAIT_INSPECTION → REJECTED */
    ProWorkProcessVO qcFail(Long id, String qcNote);

    /** 开始返工：REJECTED → REWORK */
    ProWorkProcessVO reworkStart(Long id);

    /** 返工完成：REWORK → WAIT_INSPECTION（必须复检） */
    ProWorkProcessVO reworkComplete(Long id, java.math.BigDecimal reportQty);

    /** 跳过工序：PENDING 或 READY → SKIPPED */
    ProWorkProcessVO skipProcess(Long id, String remark);

    /** 取消工序：PENDING → CANCELLED */
    ProWorkProcessVO cancelProcess(Long id, String remark);
}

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

    /** 开始工序：待开始 → 进行中 */
    ProWorkProcessVO startProWorkProcess(Long id);

    /** 完成工序：进行中 → 已完成 */
    ProWorkProcessVO completeProWorkProcess(Long id);
}

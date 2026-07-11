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

    PageResult<ProWorkProcessVO> listProWorkProcesses(Long page, Long size);

    void deleteProWorkProcess(Long id);
}

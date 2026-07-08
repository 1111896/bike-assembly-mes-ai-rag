package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.BaseProcessDTO;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.vo.BaseProcessVO;

import java.util.List;

public interface BaseProcessService extends IService<BaseProcess> {

    BaseProcessVO saveProcess(BaseProcessDTO dto);

    BaseProcessVO updateProcess(Long id, BaseProcessDTO dto);

    BaseProcessVO getProcessById(Long id);

    List<BaseProcessVO> listProcesses();

    void deleteProcess(Long id);
}

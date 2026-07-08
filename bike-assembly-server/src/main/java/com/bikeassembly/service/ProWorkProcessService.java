package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.vo.ProWorkProcessVO;

import java.util.List;

public interface ProWorkProcessService extends IService<ProWorkProcess> {

    ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto);

    ProWorkProcessVO updateProWorkProcess(Long id, ProWorkProcessDTO dto);

    ProWorkProcessVO getProWorkProcessById(Long id);

    List<ProWorkProcessVO> listProWorkProcesses();

    void deleteProWorkProcess(Long id);
}

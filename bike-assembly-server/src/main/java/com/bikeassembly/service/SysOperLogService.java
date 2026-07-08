package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysOperLogDTO;
import com.bikeassembly.entity.SysOperLog;
import com.bikeassembly.vo.SysOperLogVO;

import java.util.List;

public interface SysOperLogService extends IService<SysOperLog> {

    SysOperLogVO saveOperLog(SysOperLogDTO dto);

    SysOperLogVO updateOperLog(Long id, SysOperLogDTO dto);

    SysOperLogVO getOperLogById(Long id);

    List<SysOperLogVO> listOperLogs();

    void deleteOperLog(Long id);
}

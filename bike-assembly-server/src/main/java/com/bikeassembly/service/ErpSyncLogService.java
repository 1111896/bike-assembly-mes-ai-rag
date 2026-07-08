package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ErpSyncLogDTO;
import com.bikeassembly.entity.ErpSyncLog;
import com.bikeassembly.vo.ErpSyncLogVO;

import java.util.List;

public interface ErpSyncLogService extends IService<ErpSyncLog> {

    ErpSyncLogVO saveSyncLog(ErpSyncLogDTO dto);

    ErpSyncLogVO updateSyncLog(Long id, ErpSyncLogDTO dto);

    ErpSyncLogVO getSyncLogById(Long id);

    List<ErpSyncLogVO> listSyncLogs();

    void deleteSyncLog(Long id);
}

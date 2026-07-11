package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ErpSyncLogDTO;
import com.bikeassembly.entity.ErpSyncLog;
import com.bikeassembly.vo.ErpSyncLogVO;
import com.bikeassembly.result.PageResult;


public interface ErpSyncLogService extends IService<ErpSyncLog> {

    ErpSyncLogVO saveSyncLog(ErpSyncLogDTO dto);

    ErpSyncLogVO updateSyncLog(Long id, ErpSyncLogDTO dto);

    ErpSyncLogVO getSyncLogById(Long id);

    PageResult<ErpSyncLogVO> listSyncLogs(Long page, Long size);

    void deleteSyncLog(Long id);
}

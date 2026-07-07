package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.ErpSyncLog;
import com.bikeassembly.mapper.ErpSyncLogMapper;
import com.bikeassembly.service.ErpSyncLogService;
import org.springframework.stereotype.Service;

@Service
public class ErpSyncLogServiceImpl extends ServiceImpl<ErpSyncLogMapper, ErpSyncLog> implements ErpSyncLogService {
}

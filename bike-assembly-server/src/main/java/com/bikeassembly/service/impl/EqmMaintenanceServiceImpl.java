package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.EqmMaintenance;
import com.bikeassembly.mapper.EqmMaintenanceMapper;
import com.bikeassembly.service.EqmMaintenanceService;
import org.springframework.stereotype.Service;

@Service
public class EqmMaintenanceServiceImpl extends ServiceImpl<EqmMaintenanceMapper, EqmMaintenance> implements EqmMaintenanceService {
}

package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseEquipment;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.service.BaseEquipmentService;
import org.springframework.stereotype.Service;

@Service
public class BaseEquipmentServiceImpl extends ServiceImpl<BaseEquipmentMapper, BaseEquipment> implements BaseEquipmentService {
}

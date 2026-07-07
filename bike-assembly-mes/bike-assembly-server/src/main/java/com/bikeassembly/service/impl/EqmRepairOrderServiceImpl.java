package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.mapper.EqmRepairOrderMapper;
import com.bikeassembly.service.EqmRepairOrderService;
import org.springframework.stereotype.Service;

@Service
public class EqmRepairOrderServiceImpl extends ServiceImpl<EqmRepairOrderMapper, EqmRepairOrder> implements EqmRepairOrderService {
}

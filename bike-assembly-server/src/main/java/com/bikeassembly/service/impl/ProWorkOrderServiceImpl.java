package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.service.ProWorkOrderService;
import org.springframework.stereotype.Service;

@Service
public class ProWorkOrderServiceImpl extends ServiceImpl<ProWorkOrderMapper, ProWorkOrder> implements ProWorkOrderService {
}

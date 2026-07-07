package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.mapper.AndonAlertMapper;
import com.bikeassembly.service.AndonAlertService;
import org.springframework.stereotype.Service;

@Service
public class AndonAlertServiceImpl extends ServiceImpl<AndonAlertMapper, AndonAlert> implements AndonAlertService {
}

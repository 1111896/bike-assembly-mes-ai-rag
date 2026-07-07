package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseWorkUnit;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.service.BaseWorkUnitService;
import org.springframework.stereotype.Service;

@Service
public class BaseWorkUnitServiceImpl extends ServiceImpl<BaseWorkUnitMapper, BaseWorkUnit> implements BaseWorkUnitService {
}

package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseBom;
import com.bikeassembly.mapper.BaseBomMapper;
import com.bikeassembly.service.BaseBomService;
import org.springframework.stereotype.Service;

@Service
public class BaseBomServiceImpl extends ServiceImpl<BaseBomMapper, BaseBom> implements BaseBomService {
}

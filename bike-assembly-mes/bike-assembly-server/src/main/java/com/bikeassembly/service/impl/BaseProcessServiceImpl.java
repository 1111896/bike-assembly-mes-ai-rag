package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.service.BaseProcessService;
import org.springframework.stereotype.Service;

@Service
public class BaseProcessServiceImpl extends ServiceImpl<BaseProcessMapper, BaseProcess> implements BaseProcessService {
}

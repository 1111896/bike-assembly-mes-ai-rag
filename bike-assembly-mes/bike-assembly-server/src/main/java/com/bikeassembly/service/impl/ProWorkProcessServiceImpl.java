package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.service.ProWorkProcessService;
import org.springframework.stereotype.Service;

@Service
public class ProWorkProcessServiceImpl extends ServiceImpl<ProWorkProcessMapper, ProWorkProcess> implements ProWorkProcessService {
}

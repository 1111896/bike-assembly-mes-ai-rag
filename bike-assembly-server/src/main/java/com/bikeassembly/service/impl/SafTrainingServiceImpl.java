package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.SafTraining;
import com.bikeassembly.mapper.SafTrainingMapper;
import com.bikeassembly.service.SafTrainingService;
import org.springframework.stereotype.Service;

@Service
public class SafTrainingServiceImpl extends ServiceImpl<SafTrainingMapper, SafTraining> implements SafTrainingService {
}

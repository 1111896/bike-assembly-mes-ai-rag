package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.QmsDefect;
import com.bikeassembly.mapper.QmsDefectMapper;
import com.bikeassembly.service.QmsDefectService;
import org.springframework.stereotype.Service;

@Service
public class QmsDefectServiceImpl extends ServiceImpl<QmsDefectMapper, QmsDefect> implements QmsDefectService {
}

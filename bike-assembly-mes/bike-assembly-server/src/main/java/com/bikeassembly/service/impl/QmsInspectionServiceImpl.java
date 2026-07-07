package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.service.QmsInspectionService;
import org.springframework.stereotype.Service;

@Service
public class QmsInspectionServiceImpl extends ServiceImpl<QmsInspectionMapper, QmsInspection> implements QmsInspectionService {
}

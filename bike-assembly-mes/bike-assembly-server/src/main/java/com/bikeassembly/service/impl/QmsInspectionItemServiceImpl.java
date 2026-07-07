package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.QmsInspectionItem;
import com.bikeassembly.mapper.QmsInspectionItemMapper;
import com.bikeassembly.service.QmsInspectionItemService;
import org.springframework.stereotype.Service;

@Service
public class QmsInspectionItemServiceImpl extends ServiceImpl<QmsInspectionItemMapper, QmsInspectionItem> implements QmsInspectionItemService {
}

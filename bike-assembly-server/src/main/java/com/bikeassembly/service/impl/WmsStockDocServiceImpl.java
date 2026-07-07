package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.mapper.WmsStockDocMapper;
import com.bikeassembly.service.WmsStockDocService;
import org.springframework.stereotype.Service;

@Service
public class WmsStockDocServiceImpl extends ServiceImpl<WmsStockDocMapper, WmsStockDoc> implements WmsStockDocService {
}

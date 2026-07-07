package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.WmsInventory;
import com.bikeassembly.mapper.WmsInventoryMapper;
import com.bikeassembly.service.WmsInventoryService;
import org.springframework.stereotype.Service;

@Service
public class WmsInventoryServiceImpl extends ServiceImpl<WmsInventoryMapper, WmsInventory> implements WmsInventoryService {
}

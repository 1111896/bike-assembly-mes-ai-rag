package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.WmsLocation;
import com.bikeassembly.mapper.WmsLocationMapper;
import com.bikeassembly.service.WmsLocationService;
import org.springframework.stereotype.Service;

@Service
public class WmsLocationServiceImpl extends ServiceImpl<WmsLocationMapper, WmsLocation> implements WmsLocationService {
}

package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.mapper.BaseRouteMapper;
import com.bikeassembly.service.BaseRouteService;
import org.springframework.stereotype.Service;

@Service
public class BaseRouteServiceImpl extends ServiceImpl<BaseRouteMapper, BaseRoute> implements BaseRouteService {
}

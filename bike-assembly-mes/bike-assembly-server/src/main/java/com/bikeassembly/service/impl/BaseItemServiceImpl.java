package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.service.BaseItemService;
import org.springframework.stereotype.Service;

@Service
public class BaseItemServiceImpl extends ServiceImpl<BaseItemMapper, BaseItem> implements BaseItemService {
}

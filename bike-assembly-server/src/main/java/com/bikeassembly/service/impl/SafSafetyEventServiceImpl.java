package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.entity.SafSafetyEvent;
import com.bikeassembly.mapper.SafSafetyEventMapper;
import com.bikeassembly.service.SafSafetyEventService;
import org.springframework.stereotype.Service;

@Service
public class SafSafetyEventServiceImpl extends ServiceImpl<SafSafetyEventMapper, SafSafetyEvent> implements SafSafetyEventService {
}

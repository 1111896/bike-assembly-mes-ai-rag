package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.BaseItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BaseItemMapper extends BaseMapper<BaseItem> {
}

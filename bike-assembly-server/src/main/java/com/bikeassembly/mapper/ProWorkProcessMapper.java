package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.entity.ProWorkProcess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProWorkProcessMapper extends BaseMapper<ProWorkProcess> {

    IPage<ProWorkProcess> selectPageByCondition(Page<ProWorkProcess> page,
                                                 @Param("operatorUserId") Long operatorUserId);
}

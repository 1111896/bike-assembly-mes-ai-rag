package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.MesReportArchive;
import com.bikeassembly.vo.MesReportArchiveVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface MesReportArchiveMapper extends BaseMapper<MesReportArchive> {
    List<MesReportArchiveVO> selectOwned(@Param("userId") Long userId, @Param("now") LocalDateTime now);
    List<MesReportArchive> selectExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);
}

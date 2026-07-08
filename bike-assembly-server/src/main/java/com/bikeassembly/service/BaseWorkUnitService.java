package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.BaseWorkUnitDTO;
import com.bikeassembly.entity.BaseWorkUnit;
import com.bikeassembly.vo.BaseWorkUnitVO;

import java.util.List;

public interface BaseWorkUnitService extends IService<BaseWorkUnit> {

    BaseWorkUnitVO saveWorkUnit(BaseWorkUnitDTO dto);

    BaseWorkUnitVO updateWorkUnit(Long id, BaseWorkUnitDTO dto);

    BaseWorkUnitVO getWorkUnitById(Long id);

    List<BaseWorkUnitVO> listWorkUnits();

    void deleteWorkUnit(Long id);
}

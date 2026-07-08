package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.EqmMaintenanceDTO;
import com.bikeassembly.entity.EqmMaintenance;
import com.bikeassembly.vo.EqmMaintenanceVO;

import java.util.List;

public interface EqmMaintenanceService extends IService<EqmMaintenance> {

    EqmMaintenanceVO saveEqmMaintenance(EqmMaintenanceDTO dto);

    EqmMaintenanceVO updateEqmMaintenance(Long id, EqmMaintenanceDTO dto);

    EqmMaintenanceVO getEqmMaintenanceById(Long id);

    List<EqmMaintenanceVO> listEqmMaintenances();

    void deleteEqmMaintenance(Long id);
}

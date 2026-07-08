package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.BaseEquipmentDTO;
import com.bikeassembly.entity.BaseEquipment;
import com.bikeassembly.vo.BaseEquipmentVO;

import java.util.List;

public interface BaseEquipmentService extends IService<BaseEquipment> {

    BaseEquipmentVO saveEquipment(BaseEquipmentDTO dto);

    BaseEquipmentVO updateEquipment(Long id, BaseEquipmentDTO dto);

    BaseEquipmentVO getEquipmentById(Long id);

    List<BaseEquipmentVO> listEquipments(String equipmentCode, String equipmentName);

    void deleteEquipment(Long id);
}

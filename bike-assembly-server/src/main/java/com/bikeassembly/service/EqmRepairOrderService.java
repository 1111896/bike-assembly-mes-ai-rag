package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.EqmRepairOrderDTO;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.vo.EqmRepairOrderVO;

import java.util.List;

public interface EqmRepairOrderService extends IService<EqmRepairOrder> {

    EqmRepairOrderVO saveEqmRepairOrder(EqmRepairOrderDTO dto);

    EqmRepairOrderVO updateEqmRepairOrder(Long id, EqmRepairOrderDTO dto);

    EqmRepairOrderVO getEqmRepairOrderById(Long id);

    List<EqmRepairOrderVO> listEqmRepairOrders();

    void deleteEqmRepairOrder(Long id);
}

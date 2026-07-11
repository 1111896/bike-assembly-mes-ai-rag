package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.EqmRepairOrderDTO;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.EqmRepairOrderVO;

public interface EqmRepairOrderService extends IService<EqmRepairOrder> {

    EqmRepairOrderVO saveEqmRepairOrder(EqmRepairOrderDTO dto);

    EqmRepairOrderVO updateEqmRepairOrder(Long id, EqmRepairOrderDTO dto);

    EqmRepairOrderVO getEqmRepairOrderById(Long id);

    PageResult<EqmRepairOrderVO> listEqmRepairOrders(Long page, Long size);

    void deleteEqmRepairOrder(Long id);
}

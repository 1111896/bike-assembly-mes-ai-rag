package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.vo.ProWorkOrderVO;

import java.util.List;

public interface ProWorkOrderService extends IService<ProWorkOrder> {

    ProWorkOrderVO saveProWorkOrder(ProWorkOrderDTO dto);

    ProWorkOrderVO updateProWorkOrder(Long id, ProWorkOrderDTO dto);

    ProWorkOrderVO getProWorkOrderById(Long id);

    List<ProWorkOrderVO> listProWorkOrders(String orderNo, String productName);

    void deleteProWorkOrder(Long id);
}

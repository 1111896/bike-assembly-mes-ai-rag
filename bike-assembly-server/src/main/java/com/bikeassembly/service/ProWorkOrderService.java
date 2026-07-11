package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.ProWorkOrderVO;

public interface ProWorkOrderService extends IService<ProWorkOrder> {

    ProWorkOrderVO saveProWorkOrder(ProWorkOrderDTO dto);

    ProWorkOrderVO updateProWorkOrder(Long id, ProWorkOrderDTO dto);

    ProWorkOrderVO getProWorkOrderById(Long id);

    PageResult<ProWorkOrderVO> listProWorkOrders(Long page, Long size, String orderNo, String productName);

    void deleteProWorkOrder(Long id);
}

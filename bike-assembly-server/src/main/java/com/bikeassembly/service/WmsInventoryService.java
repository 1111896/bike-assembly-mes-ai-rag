package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.WmsInventoryDTO;
import com.bikeassembly.entity.WmsInventory;
import com.bikeassembly.vo.WmsInventoryVO;

import java.util.List;

public interface WmsInventoryService extends IService<WmsInventory> {

    WmsInventoryVO saveWmsInventory(WmsInventoryDTO dto);

    WmsInventoryVO updateWmsInventory(Long id, WmsInventoryDTO dto);

    WmsInventoryVO getWmsInventoryById(Long id);

    List<WmsInventoryVO> listWmsInventories(String itemCode, String itemName, String warehouseName);

    void deleteWmsInventory(Long id);
}

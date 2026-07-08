package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.WmsStockDocDTO;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.vo.WmsStockDocVO;

import java.util.List;

public interface WmsStockDocService extends IService<WmsStockDoc> {

    WmsStockDocVO saveWmsStockDoc(WmsStockDocDTO dto);

    WmsStockDocVO updateWmsStockDoc(Long id, WmsStockDocDTO dto);

    WmsStockDocVO getWmsStockDocById(Long id);

    List<WmsStockDocVO> listWmsStockDocs();

    void deleteWmsStockDoc(Long id);
}

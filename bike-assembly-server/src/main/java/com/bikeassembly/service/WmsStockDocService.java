package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.WmsStockDocDTO;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.WmsStockDocVO;

public interface WmsStockDocService extends IService<WmsStockDoc> {

    WmsStockDocVO saveWmsStockDoc(WmsStockDocDTO dto);

    WmsStockDocVO updateWmsStockDoc(Long id, WmsStockDocDTO dto);

    WmsStockDocVO getWmsStockDocById(Long id);

    PageResult<WmsStockDocVO> listWmsStockDocs(Long page, Long size,
                                                String docNo, String docType,
                                                String status, String keyword);

    void deleteWmsStockDoc(Long id);
}

package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.WmsLocationDTO;
import com.bikeassembly.entity.WmsLocation;
import com.bikeassembly.vo.WmsLocationVO;

import java.util.List;

public interface WmsLocationService extends IService<WmsLocation> {

    WmsLocationVO saveWmsLocation(WmsLocationDTO dto);

    WmsLocationVO updateWmsLocation(Long id, WmsLocationDTO dto);

    WmsLocationVO getWmsLocationById(Long id);

    List<WmsLocationVO> listWmsLocations();

    void deleteWmsLocation(Long id);
}

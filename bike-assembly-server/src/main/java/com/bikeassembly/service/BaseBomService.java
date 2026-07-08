package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.BaseBomDTO;
import com.bikeassembly.entity.BaseBom;
import com.bikeassembly.vo.BaseBomVO;

import java.util.List;

public interface BaseBomService extends IService<BaseBom> {

    BaseBomVO saveBom(BaseBomDTO dto);

    BaseBomVO updateBom(Long id, BaseBomDTO dto);

    BaseBomVO getBomById(Long id);

    List<BaseBomVO> listBoms();

    void deleteBom(Long id);
}

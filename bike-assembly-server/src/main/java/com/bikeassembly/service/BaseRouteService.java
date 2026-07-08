package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.BaseRouteDTO;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.vo.BaseRouteVO;

import java.util.List;

public interface BaseRouteService extends IService<BaseRoute> {

    BaseRouteVO saveRoute(BaseRouteDTO dto);

    BaseRouteVO updateRoute(Long id, BaseRouteDTO dto);

    BaseRouteVO getRouteById(Long id);

    List<BaseRouteVO> listRoutes();

    void deleteRoute(Long id);
}

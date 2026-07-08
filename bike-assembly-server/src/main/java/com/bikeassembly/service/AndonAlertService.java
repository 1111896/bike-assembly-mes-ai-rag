package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.AndonAlertDTO;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.vo.AndonAlertVO;

import java.util.List;

public interface AndonAlertService extends IService<AndonAlert> {

    AndonAlertVO saveAndonAlert(AndonAlertDTO dto);

    AndonAlertVO updateAndonAlert(Long id, AndonAlertDTO dto);

    AndonAlertVO getAndonAlertById(Long id);

    List<AndonAlertVO> listAndonAlerts();

    void deleteAndonAlert(Long id);
}
